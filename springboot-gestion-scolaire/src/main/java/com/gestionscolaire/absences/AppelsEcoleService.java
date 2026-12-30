package com.gestionscolaire.absences;

import com.gestionscolaire.dto.AbsencesDtos.*;
import com.gestionscolaire.edt.RemplacementService;
import com.gestionscolaire.edt.RemplacementService.Occupation;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Appels à faire d'après l'emploi du temps réel, remplacements compris : un par cours, ou un par demi-journée au premier cycle. Un appel fait
 * sans réseau arrive plus tard ; s'il contredit une autre saisie, rien n'est écrasé sans qu'une personne l'ait vu (ABS-01, ABS-02, règle 28).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AppelsEcoleService {

    private static final int JOURS_MAX = 8;

    private final AppelClasseRepository repository;
    private final AbsenceRepository absenceRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EnseignantRepository enseignantRepository;
    private final EleveRepository eleveRepository;
    private final RemplacementService emplois;
    private final JoursNonTravaillesService calendrier;
    private final ReglageAbsenceService reglages;
    private final MessagesAbsenceService messages;
    private final SeuilsAbsenceService seuils;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    /** Un appel attendu. enseignants : ceux qui peuvent le faire ; au premier cycle, tous ceux de la demi-journée. */
    record Attendu(Classe classe, CreneauEdt creneau, LocalDate date, DemiJournee demi, LocalTime debut, LocalTime fin, String matiere, List<Enseignant> enseignants, String salle) {

        String cle() {
            return AppelsEcoleService.cle(classe.getId(), creneau == null ? null : creneau.getId(), date, demi);
        }
    }

    static String cle(UUID classe, UUID creneau, LocalDate date, DemiJournee demi) {
        return creneau == null ? classe + "/" + date + "/" + demi : creneau + "/" + date;
    }

    /** Pour l'enseignant connecté, ses appels ; sinon ceux de la classe ou de l'enseignant demandé, avec les listes d'élèves. */
    @Transactional(readOnly = true)
    public AppelsDto lire(LocalDate du, int jours, UUID enseignantId, UUID classeId) {
        Enseignant moi = moi();
        if (moi == null && enseignantId == null && classeId == null) {
            // Un enseignant à qui la direction a ouvert davantage voit d'abord ses cours.
            moi = enseignantRepository.findByUtilisateurId(auteur.id()).orElse(null);
        }
        return entre(du, jours, moi == null ? enseignantId : moi.getId(), moi == null ? classeId : null);
    }

    private AppelsDto entre(LocalDate du, int jours, UUID enseignant, UUID classe) {
        if (enseignant == null && classe == null) {
            throw new RegleGestionException("Choisissez une classe ou un enseignant.");
        }
        LocalDate au = du.plusDays(Math.min(Math.max(jours, 1), JOURS_MAX) - 1L);
        List<Attendu> attendus = du.datesUntil(au.plusDays(1)).flatMap(jour -> attendus(jour).stream())
                .filter(a -> (enseignant == null || a.enseignants().stream().anyMatch(e -> e.getId().equals(enseignant))) && (classe == null || a.classe().getId().equals(classe))).toList();
        return new AppelsDto(presenter(attendus, du, au), attendus.stream().map(a -> a.classe().getId()).distinct().map(this::eleves).toList(), calendrier.entre(du, au));
    }

    /** Tous les appels de l'école ce jour-là. */
    @Transactional(readOnly = true)
    public List<CoursAppelDto> duJour(LocalDate jour) {
        return presenter(attendus(jour), jour, jour);
    }

    /** Heure du premier cours de chaque classe, ce jour-là. */
    @Transactional(readOnly = true)
    public Map<UUID, LocalTime> premiersCours(LocalDate jour) {
        return attendus(jour).stream().filter(a -> a.debut() != null).collect(Collectors.toMap(a -> a.classe().getId(), Attendu::debut, (a, b) -> a.isBefore(b) ? a : b));
    }

    List<Attendu> attendus(LocalDate jour) {
        boolean demiJournee = reglages.courant().isDemiJourneeCycle1();
        List<Attendu> attendus = new ArrayList<>();
        Map<String, List<Occupation>> parDemiJournee = new LinkedHashMap<>();
        for (Occupation o : emplois.occupations(jour)) {
            Classe classe = o.creneau().getClasse();
            if (demiJournee && classe.getNiveau().getCycle() == Cycle.FONDAMENTAL_1) {
                parDemiJournee.computeIfAbsent(classe.getId() + "/" + DemiJournee.de(o.heure().debut()), k -> new ArrayList<>()).add(o);
            } else {
                attendus.add(new Attendu(classe, o.creneau(), jour, DemiJournee.de(o.heure().debut()), o.heure().debut(), o.heure().fin(), o.creneau().getMatiere().getLibelle(), List.of(o.enseignant()), o.salle().getNom()));
            }
        }
        for (List<Occupation> cours : parDemiJournee.values()) {
            Occupation premier = cours.get(0), dernier = cours.get(cours.size() - 1);
            DemiJournee demi = DemiJournee.de(premier.heure().debut());
            attendus.add(new Attendu(premier.creneau().getClasse(), null, jour, demi, premier.heure().debut(), dernier.heure().fin(), demi == DemiJournee.MATIN ? "Matinée" : "Après-midi",
                    cours.stream().map(Occupation::enseignant).distinct().toList(), premier.salle().getNom()));
        }
        attendus.sort(Comparator.comparing(Attendu::debut).thenComparing(a -> a.classe().getNom()));
        return attendus;
    }

    /** Appels enregistrés entre ces dates, faits ou seulement rappelés. */
    Map<String, AppelClasse> enregistres(LocalDate du, LocalDate au) {
        return repository.findByEtablissementIdAndDateBetween(TenantContext.get(), du, au).stream().collect(Collectors.toMap(AppelsEcoleService::cle, a -> a));
    }

    private static String cle(AppelClasse a) {
        return cle(a.getClasse().getId(), a.getCreneau() == null ? null : a.getCreneau().getId(), a.getDate(), a.getDemiJournee());
    }

    private List<CoursAppelDto> presenter(List<Attendu> attendus, LocalDate du, LocalDate au) {
        Map<String, AppelClasse> faits = enregistres(du, au);
        Map<UUID, List<Absence>> absences = absenceRepository.findDesEleves(TenantContext.get(), du, au).stream().filter(a -> a.getAppel() != null).collect(Collectors.groupingBy(a -> a.getAppel().getId()));
        return attendus.stream().map(a -> {
            AppelClasse fait = faits.get(a.cle());
            return new CoursAppelDto(a.classe().getId(), a.classe().getNom(), a.creneau() == null ? null : a.creneau().getId(), a.date(), a.demi(), a.debut(), a.fin(), a.matiere(),
                    a.enseignants().stream().map(e -> e.getPrenom() + " " + e.getNom()).collect(Collectors.joining(", ")), a.salle(),
                    fait == null || fait.getStatut() != StatutAppelClasse.FAIT ? null : fait(fait, absences.getOrDefault(fait.getId(), List.of())));
        }).toList();
    }

    private static AppelFaitDto fait(AppelClasse a, List<Absence> absences) {
        return new AppelFaitDto(a.getVersion(), a.getFaitLe(), a.getFaitPar() == null ? null : a.getFaitPar().getPrenom() + " " + a.getFaitPar().getNom(),
                absences.stream().map(x -> new MarqueDto(x.getEleve().getId(), x.getType(), x.getMinutesRetard(), x.getMotif())).toList());
    }

    private ClasseAppelDto eleves(UUID classeId) {
        return new ClasseAppelDto(classeId, inscriptionRepository.findAdmis(classeId, TenantContext.get()).stream().map(Inscription::getEleve).filter(e -> e.getStatutScolarite() != StatutScolarite.SORTI)
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER)).map(e -> new EleveAppelDto(e.getId(), e.getNom(), e.getPrenom())).toList());
    }

    /** Feuilles de la semaine, à imprimer d'avance. */
    @Transactional(readOnly = true)
    public byte[] feuille(UUID classeId, LocalDate du) {
        LocalDate lundi = du.with(DayOfWeek.MONDAY);
        Enseignant moi = moi();
        if (moi != null && entre(lundi, 7, moi.getId(), null).cours().stream().noneMatch(c -> c.classeId().equals(classeId))) {
            throw new AccessDeniedException("Vous n'avez pas cours dans cette classe cette semaine.");
        }
        return FeuilleAppelPdf.generer(entre(lundi, 7, null, classeId));
    }

    public ResultatAppelDto enregistrer(AppelSaisiDto dto) {
        LocalDateTime maintenant = LocalDateTime.now();
        if (dto.date().isAfter(maintenant.toLocalDate())) {
            throw new RegleGestionException("L'appel ne se fait pas à l'avance.");
        }
        Attendu attendu = attendus(dto.date()).stream().filter(a -> a.classe().getId().equals(dto.classeId()) && a.cle().equals(cle(dto.classeId(), dto.creneauId(), dto.date(), dto.demiJournee()))).findFirst()
                .orElseThrow(() -> new RegleGestionException(calendrier.ferme(dto.date()).map(f -> "Il n'y a pas cours le " + Francs.DATE.format(dto.date()) + " : " + f + ".")
                        .orElse("Ce cours n'a pas lieu le " + Francs.DATE.format(dto.date()) + ". Rechargez la page.")));
        Enseignant moi = moi();
        if (moi != null && attendu.enseignants().stream().noneMatch(e -> e.getId().equals(moi.getId()))) {
            throw new AccessDeniedException("Ce cours n'est pas le vôtre.");
        }
        Map<UUID, MarqueDto> marques = new LinkedHashMap<>();
        for (MarqueDto m : dto.marques()) {
            if (m.type() != TypeAbsence.ABSENCE && m.type() != TypeAbsence.RETARD) {
                throw new RegleGestionException("Un élève est absent ou en retard.");
            }
            marques.put(m.eleveId(), m);
        }
        Set<UUID> eleves = eleves(dto.classeId()).eleves().stream().map(EleveAppelDto::id).collect(Collectors.toSet());

        AppelClasse appel = enregistres(dto.date(), dto.date()).get(attendu.cle());
        List<Absence> avant = appel == null ? List.of() : absenceRepository.findByAppelId(appel.getId());
        boolean dejaFait = appel != null && appel.getStatut() == StatutAppelClasse.FAIT;
        if (dejaFait && memes(avant, marques)) {
            return new ResultatAppelDto(false, fait(appel, avant));
        }
        if (dejaFait && appel.getVersion() != dto.version() && !dto.remplacer()) {
            return new ResultatAppelDto(true, fait(appel, avant));
        }
        Set<UUID> connus = avant.stream().map(a -> a.getEleve().getId()).collect(Collectors.toSet());
        // Un élève parti entre-temps garde son absence passée, mais n'en reçoit pas de nouvelle.
        marques.keySet().removeIf(id -> !eleves.contains(id) && !connus.contains(id));

        String ancien = dejaFait ? ecrire(avant) : null;
        Utilisateur auteurAppel = auteur.utilisateur();
        LocalDateTime saisi = dto.saisiLe() == null || dto.saisiLe().isAfter(maintenant) || dto.saisiLe().toLocalDate().isBefore(dto.date()) ? maintenant : dto.saisiLe();
        if (appel == null) {
            appel = AppelClasse.builder().classe(attendu.classe()).creneau(attendu.creneau()).date(dto.date()).demiJournee(attendu.demi()).build();
        }
        appel.setStatut(StatutAppelClasse.FAIT);
        appel.setFaitPar(auteurAppel);
        appel.setFaitLe(saisi);
        appel.setRecuLe(maintenant);
        appel.setEffectif(eleves.size());
        appel.setVersion(appel.getVersion() + 1);
        repository.saveAndFlush(appel);

        Map<UUID, Absence> parEleve = avant.stream().collect(Collectors.toMap(a -> a.getEleve().getId(), a -> a));
        Map<UUID, Eleve> touches = new LinkedHashMap<>();
        for (Absence a : avant) {
            if (!marques.containsKey(a.getEleve().getId())) {
                touches.put(a.getEleve().getId(), a.getEleve());
                absenceRepository.delete(a);
            }
        }
        List<Absence> apres = new ArrayList<>();
        List<Eleve> nouveaux = new ArrayList<>();
        for (MarqueDto m : marques.values()) {
            Absence a = parEleve.get(m.eleveId());
            if (a == null) {
                a = Absence.builder().eleve(eleveRepository.getReferenceById(m.eleveId())).appel(appel).creneau(attendu.creneau()).date(dto.date()).demiJournee(attendu.demi())
                        .statutJustification(StatutJustification.NON_JUSTIFIE).saisiPar(auteurAppel).dateSaisie(saisi).build();
                nouveaux.add(a.getEleve());
            }
            a.setType(m.type());
            a.setMinutesRetard(m.type() == TypeAbsence.RETARD ? m.minutes() : null);
            if (a.getStatutJustification() == StatutJustification.NON_JUSTIFIE) {
                a.setMotif(m.motif() == null || m.motif().isBlank() ? null : m.motif().trim());
            }
            apres.add(absenceRepository.save(a));
            touches.put(a.getEleve().getId(), a.getEleve());
        }
        touches.values().forEach(e -> messages.suivre(e, dto.date()));
        seuils.verifier(nouveaux);
        auteur.tracer(ancien == null ? "APPEL_FAIT" : "APPEL_CORRIGE", "AppelClasse", appel.getId(), ancien, attendu.classe().getNom() + ", " + attendu.matiere() + " du " + Francs.DATE.format(dto.date()) + " : " + ecrire(apres));
        return new ResultatAppelDto(false, fait(appel, apres));
    }

    private static boolean memes(List<Absence> absences, Map<UUID, MarqueDto> marques) {
        return absences.size() == marques.size() && absences.stream().allMatch(a -> {
            MarqueDto m = marques.get(a.getEleve().getId());
            return m != null && m.type() == a.getType() && (m.type() == TypeAbsence.ABSENCE || Objects.equals(m.minutes(), a.getMinutesRetard()))
                    && Objects.equals(m.motif() == null || m.motif().isBlank() ? null : m.motif().trim(), a.getMotif());
        });
    }

    private static String ecrire(List<Absence> absences) {
        return absences.isEmpty() ? "tous présents" : absences.stream().map(a -> a.getEleve().getPrenom() + " " + a.getEleve().getNom() + (a.getType() == TypeAbsence.ABSENCE ? " absent" : " en retard")).collect(Collectors.joining(", "));
    }

    /** Null si le compte n'est pas limité à ses propres cours. */
    private Enseignant moi() {
        return securityService.limiteASesCours() ? enseignantRepository.findByUtilisateurId(auteur.id()).orElseThrow(() -> new AccessDeniedException("Aucun profil enseignant n'est lié à ce compte.")) : null;
    }
}
