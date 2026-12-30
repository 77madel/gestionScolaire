package com.gestionscolaire.passage;

import com.gestionscolaire.dto.PassageDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.AvisOrientation;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/** Aide au choix de la filière après la 9e, la 10e et la 11e : résultats, vœux et places (EXA-06). */
@Service
@RequiredArgsConstructor
@Transactional
public class OrientationService {

    private final InscriptionRepository inscriptionRepository;
    private final ClasseRepository classeRepository;
    private final NiveauRepository niveauRepository;
    private final FiliereRepository filiereRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final EtablissementRepository etablissementRepository;
    private final VoeuOrientationRepository repository;
    private final DecisionFinAnneeRepository decisionRepository;
    private final BulletinRepository bulletinRepository;
    private final BulletinMatiereRepository ligneRepository;
    private final ReglagePassageRepository reglageRepository;
    private final ReglesCycleResolver regles;
    private final AuteurCourant auteur;

    /** Classes après lesquelles l'élève choisit entre plusieurs filières. */
    @Transactional(readOnly = true)
    public List<ClasseChoixDto> classes(UUID annee) {
        Map<UUID, Boolean> choix = new HashMap<>();
        return classeRepository.findCompletes(annee, TenantContext.get()).stream().filter(c -> choix.computeIfAbsent(c.getNiveau().getId(), x -> !classesSuivantes(c).classes().isEmpty())).map(c -> new ClasseChoixDto(c.getId(), c.getNom())).toList();
    }

    /** Celles de l'année suivante si elle est déjà préparée, sinon celles de cette année. */
    private record Suivantes(Niveau niveau, AnneeScolaire annee, List<Classe> classes) {
    }

    private Suivantes classesSuivantes(Classe classe) {
        Niveau suivant = niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(classe.getNiveau().getOrdre(), TenantContext.get()).orElse(null);
        if (suivant == null) {
            return new Suivantes(null, null, List.of());
        }
        AnneeScolaire celleCi = classe.getAnneeScolaire();
        List<AnneeScolaire> annees = anneeRepository.findByEtablissementId(TenantContext.get()).stream().filter(a -> !a.getDateDebut().isBefore(celleCi.getDateDebut()))
                .sorted(Comparator.comparing(AnneeScolaire::getDateDebut)).limit(2).sorted(Comparator.comparing(AnneeScolaire::getDateDebut).reversed()).toList();
        for (AnneeScolaire a : annees) {
            List<Classe> classes = classeRepository.findCompletes(a.getId(), TenantContext.get()).stream().filter(c -> c.getNiveau().getId().equals(suivant.getId()) && c.getFiliere() != null).toList();
            if (!classes.isEmpty()) {
                return new Suivantes(suivant, a, classes);
            }
        }
        return new Suivantes(suivant, null, List.of());
    }

    @Transactional(readOnly = true)
    public ClasseOrientationDto classe(UUID classeId) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        Suivantes suivantes = classesSuivantes(classe);
        UUID annee = classe.getAnneeScolaire().getId();
        List<Inscription> eleves = inscriptionRepository.findAdmis(classeId, TenantContext.get()).stream().filter(i -> i.getEleve().getStatutScolarite() != StatutScolarite.SORTI)
                .sorted(Comparator.comparing((Inscription i) -> i.getEleve().getNom()).thenComparing(i -> i.getEleve().getPrenom())).toList();
        List<DecisionFinAnnee> decisions = decisionRepository.deLAnnee(annee, TenantContext.get());
        Map<UUID, DecisionFinAnnee> parEleve = decisions.stream().collect(Collectors.toMap(d -> d.getEleve().getId(), d -> d, (a, b) -> b.getStatut() == StatutDecision.VALIDEE ? b : a));
        Map<UUID, List<Bulletin>> bulletins = eleves.isEmpty() ? Map.of() : bulletinRepository.dernieresDeLAnnee(eleves.stream().map(i -> i.getEleve().getId()).toList(), annee).stream().collect(Collectors.groupingBy(b -> b.getEleve().getId()));
        Map<UUID, List<BulletinMatiere>> lignes = ligneRepository.findByBulletinIdIn(bulletins.values().stream().flatMap(List::stream).map(Bulletin::getId).toList()).stream().collect(Collectors.groupingBy(l -> l.getBulletin().getId()));
        Map<UUID, List<VoeuOrientation>> voeux = repository.findByInscriptionIdInOrderByRang(eleves.stream().map(Inscription::getId).toList()).stream().collect(Collectors.groupingBy(v -> v.getInscription().getId()));
        List<EleveOrientationDto> liste = eleves.stream().map(i -> {
            List<Bulletin> siens = bulletins.getOrDefault(i.getEleve().getId(), List.of());
            DecisionFinAnnee d = parEleve.get(i.getEleve().getId());
            return new EleveOrientationDto(i.getId(), i.getEleve().getMatricule(), CampagnePassage.nom(i.getEleve()), moyenne(siens.stream().map(Bulletin::getMoyenneGenerale).toList()), matieres(siens, lignes),
                    voeux.getOrDefault(i.getId(), List.of()).stream().map(OrientationService::voeu).toList(), d == null || d.getStatut() != StatutDecision.VALIDEE ? null : d.getTypeDecision().name(),
                    d == null || d.getFiliereValidee() == null ? null : d.getFiliereValidee().getLibelle());
        }).toList();
        return new ClasseOrientationDto(classe.getId(), classe.getNom(), suivantes.niveau() == null ? null : suivantes.niveau().getLibelle(), regles.pour(classe).bareme().echelleMoyenne().intValue(), reglageRepository.de(TenantContext.get()).getVoeuxMax(),
                suivantes.annee() == null ? null : suivantes.annee().getLibelle(), places(suivantes, decisions, annee), liste);
    }

    private static BigDecimal moyenne(List<BigDecimal> valeurs) {
        List<BigDecimal> connues = valeurs.stream().filter(Objects::nonNull).toList();
        return connues.isEmpty() ? null : connues.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(connues.size()), 2, java.math.RoundingMode.HALF_UP);
    }

    /** Moyenne de l'année dans chaque matière, la meilleure d'abord. */
    private static List<MatiereMoyenneDto> matieres(List<Bulletin> bulletins, Map<UUID, List<BulletinMatiere>> lignes) {
        return bulletins.stream().flatMap(b -> lignes.getOrDefault(b.getId(), List.of()).stream()).collect(Collectors.groupingBy(l -> l.getMatiere().getLibelle(), Collectors.mapping(BulletinMatiere::getMoyenneMatiere, Collectors.toList())))
                .entrySet().stream().map(m -> new MatiereMoyenneDto(m.getKey(), moyenne(m.getValue()))).filter(m -> m.moyenne() != null)
                .sorted(Comparator.comparing(MatiereMoyenneDto::moyenne).reversed().thenComparing(MatiereMoyenneDto::matiere)).toList();
    }

    private List<PlacesFiliereDto> places(Suivantes s, List<DecisionFinAnnee> decisions, UUID annee) {
        if (s.classes().isEmpty()) {
            return List.of();
        }
        Map<UUID, List<Classe>> parFiliere = s.classes().stream().collect(Collectors.groupingBy(c -> c.getFiliere().getId()));
        List<UUID> inscrits = inscriptionRepository.findComptes(annee, TenantContext.get()).stream().map(Inscription::getId).toList();
        Map<UUID, Long> premiers = inscrits.isEmpty() ? Map.of() : repository.findByInscriptionIdInOrderByRang(inscrits).stream().filter(v -> v.getRang() == 1).collect(Collectors.groupingBy(v -> v.getFiliere().getId(), Collectors.counting()));
        return parFiliere.values().stream().map(classes -> {
            Filiere f = classes.get(0).getFiliere();
            return new PlacesFiliereDto(f.getId(), f.getLibelle(), classes.stream().mapToInt(Classe::getEffectifMax).sum(), (int) decisions.stream().filter(d -> d.getStatut() == StatutDecision.VALIDEE && d.getFiliereValidee() != null
                    && d.getFiliereValidee().getId().equals(f.getId()) && d.getNiveauValide() != null && d.getNiveauValide().getId().equals(s.niveau().getId())).count(), premiers.getOrDefault(f.getId(), 0L).intValue());
        }).sorted(Comparator.comparing(PlacesFiliereDto::filiere)).toList();
    }

    private static VoeuDto voeu(VoeuOrientation v) {
        return new VoeuDto(v.getFiliere().getId(), v.getFiliere().getLibelle(), v.getAvis());
    }

    /** L'école écrit les vœux et l'avis du conseil sur chacun. */
    public void ecrire(UUID inscriptionId, VoeuxSaisieDto dto) {
        Inscription i = inscriptionRepository.findById(inscriptionId).orElseThrow(() -> new ResourceNotFoundException("Inscription", inscriptionId));
        enregistrer(i, dto, true);
        auteur.tracer("VOEUX_ORIENTATION", "Eleve", i.getEleve().getId(), null, dto.voeux().size() + " vœu(x)");
    }

    private void enregistrer(Inscription i, VoeuxSaisieDto dto, boolean ecole) {
        int max = reglageRepository.de(TenantContext.get()).getVoeuxMax();
        if (dto.voeux().size() > max) {
            throw new RegleGestionException("L'école accepte " + max + " vœu(x) au plus.");
        }
        if (dto.voeux().stream().map(VoeuDto::filiereId).distinct().count() < dto.voeux().size()) {
            throw new RegleGestionException("La même filière est demandée deux fois.");
        }
        Set<UUID> possibles = classesSuivantes(i.getClasse()).classes().stream().map(c -> c.getFiliere().getId()).collect(Collectors.toSet());
        List<VoeuOrientation> anciens = repository.findByInscriptionIdInOrderByRang(List.of(i.getId()));
        Map<UUID, AvisOrientation> avis = anciens.stream().collect(Collectors.toMap(v -> v.getFiliere().getId(), VoeuOrientation::getAvis));
        repository.deleteAll(anciens);
        repository.flush();
        int rang = 0;
        for (VoeuDto v : dto.voeux()) {
            if (!possibles.contains(v.filiereId())) {
                throw new RegleGestionException("Cette filière n'existe pas après la classe de l'élève.");
            }
            repository.save(VoeuOrientation.builder().inscription(i).rang(++rang).filiere(filiereRepository.findById(v.filiereId()).orElseThrow())
                    .avis(ecole && v.avis() != null ? v.avis() : avis.getOrDefault(v.filiereId(), AvisOrientation.EN_ATTENTE)).build());
        }
    }

    // --- La famille ---

    /** Null si cet élève n'a pas de filière à choisir cette année. L'avis du conseil n'est montré qu'une fois les vœux fermés. */
    @Transactional(readOnly = true)
    public VoeuxFamilleDto famille(UUID eleveId) {
        Inscription i = inscription(eleveId).orElse(null);
        Suivantes s = i == null ? null : classesSuivantes(i.getClasse());
        ReglagePassage r = reglageRepository.de(TenantContext.get());
        if (s == null || s.classes().isEmpty() || r.getVoeuxJusquAu() == null) {
            return null;
        }
        boolean ouvert = r.voeuxOuverts();
        return new VoeuxFamilleDto(ouvert, r.getVoeuxJusquAu(), r.getVoeuxMax(), s.niveau().getLibelle(), s.classes().stream().map(Classe::getFiliere).collect(Collectors.toMap(Filiere::getId, f -> f, (a, b) -> a)).values().stream()
                .sorted(Comparator.comparing(Filiere::getLibelle)).map(f -> new VoeuDto(f.getId(), f.getLibelle(), null)).toList(),
                repository.findByInscriptionIdInOrderByRang(List.of(i.getId())).stream().map(v -> new VoeuDto(v.getFiliere().getId(), v.getFiliere().getLibelle(), ouvert ? null : v.getAvis())).toList());
    }

    public void ecrireFamille(UUID eleveId, VoeuxSaisieDto dto) {
        if (!reglageRepository.de(TenantContext.get()).voeuxOuverts()) {
            throw new RegleGestionException("Les vœux sont fermés. Adressez-vous à l'école.");
        }
        enregistrer(inscription(eleveId).orElseThrow(() -> new RegleGestionException("Cet élève n'est pas inscrit cette année.")), dto, false);
    }

    private Optional<Inscription> inscription(UUID eleveId) {
        return etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive).flatMap(a -> inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleveId, a.getId())).filter(i -> i.getStatut().estAdmis());
    }
}
