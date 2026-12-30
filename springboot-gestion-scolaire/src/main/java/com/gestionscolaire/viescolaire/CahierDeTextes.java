package com.gestionscolaire.viescolaire;

import com.gestionscolaire.dto.VieScolaireDtos.*;
import com.gestionscolaire.edt.RemplacementService;
import com.gestionscolaire.edt.RemplacementService.Occupation;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/** Leçons faites, devoirs à rendre, et avancement du programme comparé à ce qui est prévu (VIE-03). */
@Service
@RequiredArgsConstructor
@Transactional
public class CahierDeTextes {

    private static final int JOURS_MAX = 31;

    private final LeconRepository repository;
    private final ProgressionPrevueRepository progressionRepository;
    private final PeriodeRepository periodeRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final NiveauRepository niveauRepository;
    private final RemplacementService emplois;
    private final ElevesPresents eleves;
    private final AuteurCourant auteur;

    // --- L'enseignant ---

    /** Ses cours des jours passés, le plus récent d'abord ; un cours qu'il a donné à la place d'un autre compte aussi. */
    @Transactional(readOnly = true)
    public List<CoursCahierDto> miens(Enseignant moi, LocalDate du, LocalDate au) {
        verifier(du, au);
        LocalDate fin = au.isAfter(LocalDate.now()) ? LocalDate.now() : au;
        Map<String, Lecon> ecrites = repository.findByEnseignantIdAndDateLeconBetweenOrderByDateLeconDesc(moi.getId(), du, fin).stream().collect(Collectors.toMap(l -> cle(l.getClasse().getId(), l.getMatiere().getId(), l.getDateLecon()), l -> l));
        Map<String, Integer> derniers = derniers();
        Map<String, CoursCahierDto> cours = new LinkedHashMap<>();
        for (LocalDate jour = fin; !jour.isBefore(du); jour = jour.minusDays(1)) {
            for (Occupation o : emplois.duJour(moi.getId(), jour)) {
                Classe c = o.creneau().getClasse();
                Matiere m = o.creneau().getMatiere();
                String cle = cle(c.getId(), m.getId(), jour);
                Lecon l = ecrites.remove(cle);
                cours.putIfAbsent(cle, new CoursCahierDto(c.getId(), c.getNom(), m.getId(), m.getLibelle(), jour, l == null ? null : presenter(l), derniers.get(c.getId() + "/" + m.getId())));
            }
        }
        // Une leçon écrite un jour sans cours prévu, ou dont le cours a changé depuis.
        ecrites.values().forEach(l -> cours.put(cle(l.getClasse().getId(), l.getMatiere().getId(), l.getDateLecon()), new CoursCahierDto(l.getClasse().getId(), l.getClasse().getNom(), l.getMatiere().getId(), l.getMatiere().getLibelle(),
                l.getDateLecon(), presenter(l), derniers.get(l.getClasse().getId() + "/" + l.getMatiere().getId()))));
        return cours.values().stream().sorted(Comparator.comparing(CoursCahierDto::date).reversed().thenComparing(CoursCahierDto::classe)).toList();
    }

    public void ecrire(Enseignant moi, LeconSaisieDto dto) {
        if (dto.devoirsPourLe() != null && dto.devoirsPourLe().isBefore(dto.date())) {
            throw new RegleGestionException("Les devoirs sont à rendre après le cours.");
        }
        boolean devoirs = dto.devoirs() != null && !dto.devoirs().isBlank();
        if (!devoirs && dto.devoirsPourLe() != null) {
            throw new RegleGestionException("Écrivez les devoirs à rendre pour cette date.");
        }
        AnneeScolaire annee = eleves.annee().orElseThrow(() -> new RegleGestionException("L'école n'a pas d'année en cours."));
        if (dto.date().isBefore(annee.getDateDebut())) {
            throw new RegleGestionException("Cette date est avant le début de l'année.");
        }
        List<Occupation> duJour = emplois.duJour(moi.getId(), dto.date());
        Occupation cours = duJour.stream().filter(o -> o.creneau().getClasse().getId().equals(dto.classeId()) && o.creneau().getMatiere().getId().equals(dto.matiereId())).findFirst().orElse(null);
        if (cours == null && affectationRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(moi.getId(), dto.classeId(), dto.matiereId(), annee.getId()).isEmpty()) {
            throw new AccessDeniedException("Ce cours n'est pas le vôtre.");
        }
        Classe classe = classeRepository.findById(dto.classeId()).orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId()));
        // Des classes réunies suivent la même leçon.
        String reunies = cours == null ? null : cours.creneau().getCodeRegroupement();
        List<Classe> classes = reunies == null ? List.of(classe) : duJour.stream().filter(o -> reunies.equals(o.creneau().getCodeRegroupement())).map(o -> o.creneau().getClasse()).distinct().toList();
        Matiere matiere = matiereRepository.findById(dto.matiereId()).orElseThrow(() -> new ResourceNotFoundException("Matière", dto.matiereId()));
        for (Classe c : classes) {
            Lecon l = repository.findByClasseIdAndMatiereIdAndEnseignantIdAndDateLecon(c.getId(), matiere.getId(), moi.getId(), dto.date())
                    .orElseGet(() -> Lecon.builder().classe(c).matiere(matiere).enseignant(moi).dateLecon(dto.date()).build());
            l.setContenu(dto.contenu().trim());
            l.setDevoirs(devoirs ? dto.devoirs().trim() : null);
            l.setDevoirsPourLe(devoirs ? dto.devoirsPourLe() : null);
            l.setAvancement(dto.avancement());
            l.setSaisieLe(LocalDateTime.now());
            repository.save(l);
        }
    }

    public void effacer(Enseignant moi, UUID id) {
        Lecon l = repository.findById(id).filter(x -> x.getEnseignant().getId().equals(moi.getId())).orElseThrow(() -> new ResourceNotFoundException("Leçon", id));
        repository.delete(l);
    }

    // --- La pédagogie ---

    @Transactional(readOnly = true)
    public List<LeconDto> deLaClasse(UUID classeId, LocalDate du, LocalDate au) {
        if (au.isBefore(du) || du.plusYears(1).isBefore(au)) {
            throw new RegleGestionException("Choisissez une période d'un an au plus.");
        }
        return repository.findByClasseIdAndEtablissementIdAndDateLeconBetweenOrderByDateLeconDesc(classeId, TenantContext.get(), du, au).stream().map(CahierDeTextes::presenter).toList();
    }

    /** Une ligne par classe et matière enseignée cette année. */
    @Transactional(readOnly = true)
    public List<SuiviCahierDto> suivi() {
        AnneeScolaire annee = eleves.annee().orElse(null);
        if (annee == null) {
            return List.of();
        }
        Map<String, Object[]> comptes = repository.compter(TenantContext.get(), annee.getDateDebut(), annee.getDateFin()).stream().collect(Collectors.toMap(l -> l[0] + "/" + l[1], l -> l));
        Map<String, Integer> derniers = derniers();
        Map<String, List<ProgressionPrevue>> progressions = progressionRepository.findByEtablissementIdAndPeriodeAnneeScolaireId(TenantContext.get(), annee.getId()).stream()
                .collect(Collectors.groupingBy(p -> p.getNiveau().getId() + "/" + p.getMatiere().getId()));
        Map<String, List<AffectationEnseignant>> cours = affectationRepository.findByAnneeScolaireIdAndEtablissementId(annee.getId(), TenantContext.get()).stream().collect(Collectors.groupingBy(a -> a.getClasse().getId() + "/" + a.getMatiere().getId()));
        return cours.entrySet().stream().map(e -> {
            AffectationEnseignant a = e.getValue().get(0);
            Object[] n = comptes.get(e.getKey());
            UUID niveau = a.getClasse().getNiveau().getId();
            return new SuiviCahierDto(a.getClasse().getId(), a.getClasse().getNom(), niveau, a.getMatiere().getId(), a.getMatiere().getLibelle(),
                    e.getValue().stream().map(x -> x.getEnseignant().getPrenom() + " " + x.getEnseignant().getNom()).distinct().collect(Collectors.joining(", ")), n == null ? 0 : ((Number) n[2]).longValue(), n == null ? null : (LocalDate) n[3],
                    derniers.get(e.getKey()), prevu(annee, progressions.getOrDefault(niveau + "/" + a.getMatiere().getId(), List.of()), LocalDate.now()));
        }).sorted(Comparator.comparing(SuiviCahierDto::classe).thenComparing(SuiviCahierDto::matiere)).toList();
    }

    /** Part du programme attendue ce jour-là : en ligne droite entre les fins de période réglées, ou d'un bout à l'autre de l'année. */
    static int prevu(AnneeScolaire annee, List<ProgressionPrevue> reglees, LocalDate jour) {
        LocalDate depuis = annee.getDateDebut();
        int acquis = 0;
        if (!jour.isAfter(depuis)) {
            return 0;
        }
        for (ProgressionPrevue p : reglees.stream().sorted(Comparator.comparing(x -> x.getPeriode().getDateFin())).toList()) {
            LocalDate fin = p.getPeriode().getDateFin();
            if (!jour.isAfter(fin)) {
                return entre(depuis, acquis, fin, p.getPourcentage(), jour);
            }
            depuis = fin;
            acquis = p.getPourcentage();
        }
        return reglees.isEmpty() ? entre(depuis, 0, annee.getDateFin(), 100, jour) : acquis;
    }

    private static int entre(LocalDate du, int de, LocalDate au, int a, LocalDate jour) {
        long duree = ChronoUnit.DAYS.between(du, au);
        return duree <= 0 ? a : (int) Math.min(a, de + (a - de) * ChronoUnit.DAYS.between(du, jour) / duree);
    }

    @Transactional(readOnly = true)
    public List<ProgressionDto> progression(UUID niveauId, UUID matiereId) {
        AnneeScolaire annee = eleves.annee().orElseThrow(() -> new RegleGestionException("L'école n'a pas d'année en cours."));
        Map<UUID, Integer> reglees = reglees(annee, niveauId, matiereId).stream().collect(Collectors.toMap(p -> p.getPeriode().getId(), ProgressionPrevue::getPourcentage));
        return periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId()).stream().map(p -> new ProgressionDto(p.getId(), p.getLibelle(), reglees.get(p.getId()))).toList();
    }

    private List<ProgressionPrevue> reglees(AnneeScolaire annee, UUID niveauId, UUID matiereId) {
        return progressionRepository.findByEtablissementIdAndPeriodeAnneeScolaireId(TenantContext.get(), annee.getId()).stream().filter(p -> p.getNiveau().getId().equals(niveauId) && p.getMatiere().getId().equals(matiereId)).toList();
    }

    /** Tout vide : le programme avance avec le calendrier. */
    public void regler(ProgressionSaisieDto dto) {
        AnneeScolaire annee = eleves.annee().orElseThrow(() -> new RegleGestionException("L'école n'a pas d'année en cours."));
        Niveau niveau = niveauRepository.findById(dto.niveauId()).orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId()));
        Matiere matiere = matiereRepository.findById(dto.matiereId()).orElseThrow(() -> new ResourceNotFoundException("Matière", dto.matiereId()));
        Map<UUID, Integer> voulues = dto.periodes().stream().filter(p -> p.periodeId() != null && p.pourcentage() != null).collect(Collectors.toMap(ProgressionDto::periodeId, ProgressionDto::pourcentage, (a, b) -> b));
        List<ProgressionPrevue> nouvelles = new ArrayList<>();
        int avant = 0;
        for (Periode p : periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId())) {
            Integer pourcentage = voulues.get(p.getId());
            if (pourcentage == null) {
                continue;
            }
            if (pourcentage < avant) {
                throw new RegleGestionException("Le programme ne recule pas : " + p.getLibelle() + " doit être à " + avant + " % au moins.");
            }
            avant = pourcentage;
            nouvelles.add(ProgressionPrevue.builder().niveau(niveau).matiere(matiere).periode(p).pourcentage(pourcentage).build());
        }
        progressionRepository.deleteAll(reglees(annee, niveau.getId(), matiere.getId()));
        progressionRepository.flush();
        progressionRepository.saveAll(nouvelles);
        auteur.tracer("PROGRESSION_REGLEE", "Matiere", matiere.getId(), null, niveau.getLibelle() + " : " + nouvelles.stream().map(p -> p.getPeriode().getLibelle() + " " + p.getPourcentage() + " %").collect(Collectors.joining(", ")));
    }

    // --- La famille ---

    /** Les leçons de sa classe, sur les derniers jours. */
    @Transactional(readOnly = true)
    public List<LeconDto> pourEleve(UUID eleveId) {
        Inscription i = eleves.parEleve().get(eleveId);
        LocalDate jour = LocalDate.now();
        return i == null ? List.of() : deLaClasse(i.getClasse().getId(), jour.minusDays(JOURS_MAX), jour);
    }

    private Map<String, Integer> derniers() {
        return eleves.annee().map(a -> repository.avancements(TenantContext.get(), a.getDateDebut(), a.getDateFin()).stream()
                .collect(Collectors.toMap(l -> l.getClasse().getId() + "/" + l.getMatiere().getId(), Lecon::getAvancement, Math::max))).orElse(Map.of());
    }

    private static String cle(UUID classe, UUID matiere, LocalDate jour) {
        return classe + "/" + matiere + "/" + jour;
    }

    private static void verifier(LocalDate du, LocalDate au) {
        if (au.isBefore(du) || ChronoUnit.DAYS.between(du, au) > JOURS_MAX) {
            throw new RegleGestionException("Choisissez un mois au plus.");
        }
    }

    private static LeconDto presenter(Lecon l) {
        return new LeconDto(l.getId(), l.getClasse().getNom(), l.getMatiere().getId(), l.getMatiere().getLibelle(), l.getEnseignant().getPrenom() + " " + l.getEnseignant().getNom(), l.getDateLecon(), l.getContenu(), l.getDevoirs(),
                l.getDevoirsPourLe(), l.getAvancement());
    }
}
