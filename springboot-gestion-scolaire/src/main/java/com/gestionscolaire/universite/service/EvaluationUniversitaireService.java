package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.universite.model.ControleNotes;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.ExamenPlace;
import com.gestionscolaire.universite.model.Justificatif;
import com.gestionscolaire.universite.model.NoteUniversitaire;
import com.gestionscolaire.universite.model.SecondeNote;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.StatutControle;
import com.gestionscolaire.universite.model.TypeEvaluation;
import com.gestionscolaire.universite.model.TypePeriode;
import com.gestionscolaire.universite.repository.ControleNotesRepository;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.DoubleCorrectionRepository;
import com.gestionscolaire.universite.repository.ExamenPlaceRepository;
import com.gestionscolaire.universite.repository.SecondeNoteRepository;
import com.gestionscolaire.universite.repository.NoteUniversitaireRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import com.gestionscolaire.universite.service.ResultatNotes.Repassage;
import com.gestionscolaire.universite.web.EvaluationDtos.CoursDetailDto;
import com.gestionscolaire.universite.web.EvaluationDtos.CoursNotesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.DatesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.EpreuveDto;
import com.gestionscolaire.universite.web.EvaluationDtos.EpreuveSaisieDto;
import com.gestionscolaire.universite.web.EvaluationDtos.SessionDto;
import com.gestionscolaire.universite.web.PlanningDtos.PeriodeCoursDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Épreuves d'un EC, avancement de la saisie et contrôle des notes (EF-EVA-01, 08 et 11). */
@Service
@RequiredArgsConstructor
@Transactional
public class EvaluationUniversitaireService {

    private final EvaluationUniversitaireRepository evaluationRepository;
    private final NoteUniversitaireRepository noteRepository;
    private final ControleNotesRepository controleRepository;
    private final OrganisationExamenRepository examenRepository;
    private final ExamenPlaceRepository placeRepository;
    private final DoubleCorrectionRepository doubleRepository;
    private final SecondeNoteRepository secondeRepository;
    private final CalculAssiduite assiduite;
    private final EffetsJury effetsJury;
    private final ReferentielNotes referentielNotes;
    private final ReferentielPlanning referentiel;
    private final ResultatNotes resultats;
    private final ReglesNotes regles;
    private final AnneeUniversitaireService anneeService;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** Un cours, ses étudiants, ses épreuves et les cases remplies de chacune. */
    record Situation(Cours cours, List<Etudiant> etudiants, List<EvaluationUniversitaire> evaluations, Map<UUID, Map<UUID, NoteUniversitaire>> notes) {

        /** Étudiants qui passent une épreuve pondérée ou un remplacement. */
        List<Etudiant> passent(EvaluationUniversitaire e) {
            if (e.getType() != TypeEvaluation.REMPLACEMENT) {
                return etudiants;
            }
            Map<UUID, NoteUniversitaire> remplacees = notes.getOrDefault(e.getRemplaceId(), Map.of());
            return etudiants.stream().filter(x -> remplacees.containsKey(x.id()) && remplacees.get(x.id()).getEtat() == EtatNote.ABSENT_JUSTIFIE).toList();
        }

        int remplies(EvaluationUniversitaire e, List<Etudiant> passent) {
            Set<UUID> remplies = notes.getOrDefault(e.getId(), Map.of()).keySet();
            return (int) passent.stream().filter(x -> remplies.contains(x.id())).count();
        }

        List<EvaluationUniversitaire> session(int session) {
            return evaluations.stream().filter(e -> e.getType().session() == session).toList();
        }
    }

    // --- Lecture ---

    /** Avancement de la saisie d'un semestre : la scolarité y voit les EC en retard (EF-EVA-11). */
    @Transactional(readOnly = true)
    public List<CoursNotesDto> avancement(UUID anneeId, UUID formationId, int semestre) {
        return referentielNotes.semestre(anneeId, formationId, semestre).stream().map(c -> presenter(situation(c))).toList();
    }

    @Transactional(readOnly = true)
    public List<CoursNotesDto> miens() {
        return referentielNotes.miens().stream().map(c -> presenter(situation(c))).toList();
    }

    @Transactional(readOnly = true)
    public CoursDetailDto detail(UUID anneeId, UUID ecId) {
        return detail(referentielNotes.accessible(anneeId, ecId));
    }

    private CoursDetailDto detail(Cours cours) {
        Situation s = situation(cours);
        Repassage repassage = resultats.repassage(cours, s.etudiants());
        boolean ouverte = !anneeService.estCloturee(cours.annee().getId());
        return new CoursDetailDto(presenter(s), cours.poidsControleContinu(), s.evaluations().stream().map(e -> presenter(s, e, repassage)).toList(),
                session(s, 1, repassage), session(s, 2, repassage), dates(cours, TypePeriode.COURS), dates(cours, TypePeriode.SESSION_NORMALE),
                dates(cours, TypePeriode.RATTRAPAGE), repassage.connus() ? (Integer) repassage.inscriptions().size() : null, ouverte,
                ouverte && peutSaisir(), ouverte && contexte.peut(Droit.NOTES_VERROUILLER));
    }

    // --- Épreuves (EF-EVA-01) ---

    public CoursDetailDto creer(UUID anneeId, UUID ecId, EpreuveSaisieDto dto) {
        Cours cours = modifiable(referentielNotes.accessible(anneeId, ecId));
        Situation s = situation(cours);
        exigerSaisie(cours, dto.type().session());
        verifier(s, dto, null);
        EvaluationUniversitaire e = evaluationRepository.saveAndFlush(EvaluationUniversitaire.builder().anneeId(anneeId).ecId(ecId).ecCode(cours.code()).type(dto.type())
                .intitule(dto.intitule().trim()).date(dto.date()).poids(dto.poids()).bareme(dto.bareme()).remplaceId(dto.remplaceId()).build());
        contexte.tracer("CREATION_EVALUATION", "Evaluation", e.getId(), null, decrire(cours, e));
        return detail(cours);
    }

    public CoursDetailDto modifier(UUID id, EpreuveSaisieDto dto) {
        EvaluationUniversitaire e = evaluation(id);
        Cours cours = modifiable(referentielNotes.accessible(e.getAnneeId(), e.getEcId()));
        Situation s = situation(cours);
        exigerSaisie(cours, e.getType().session());
        if (dto.type() != e.getType() || !Objects.equals(dto.remplaceId(), e.getRemplaceId())) {
            throw new RegleGestionException("Le type d'une épreuve ne change pas : supprimez-la et créez-en une autre.");
        }
        verifier(s, dto, e);
        if (!s.notes().getOrDefault(id, Map.of()).isEmpty()) {
            if (dto.bareme().compareTo(e.getBareme()) != 0) {
                throw new RegleGestionException("Des notes sont déjà saisies sur " + nombre(e) + " : le barème ne change plus.");
            }
            if (dto.date().isAfter(LocalDate.now())) {
                throw new RegleGestionException("Des notes sont déjà saisies : l'épreuve ne peut pas être placée dans le futur.");
            }
        }
        if (!dto.date().equals(e.getDate()) && examenRepository.existsById(id)) {
            throw new RegleGestionException("L'heure et les salles de cette épreuve sont fixées : la scolarité change sa date depuis « Examens ».");
        }
        String avant = decrire(cours, e);
        e.setIntitule(dto.intitule().trim());
        e.setDate(dto.date());
        e.setPoids(dto.poids());
        e.setBareme(dto.bareme());
        evaluationRepository.saveAndFlush(e);
        contexte.tracer("MODIFICATION_EVALUATION", "Evaluation", id, avant, decrire(cours, e));
        return detail(cours);
    }

    public CoursDetailDto supprimer(UUID id) {
        EvaluationUniversitaire e = evaluation(id);
        Cours cours = modifiable(referentielNotes.accessible(e.getAnneeId(), e.getEcId()));
        exigerSaisie(cours, e.getType().session());
        if (noteRepository.existsByEvaluationId(id) || secondeRepository.existsByEvaluationId(id)) {
            throw new RegleGestionException("Des notes sont déjà saisies pour cette épreuve : videz d'abord ses cases.");
        }
        if (situation(cours).evaluations().stream().anyMatch(x -> id.equals(x.getRemplaceId()))) {
            throw new RegleGestionException("Une épreuve de remplacement dépend de celle-ci : supprimez-la d'abord.");
        }
        if (examenRepository.existsById(id)) {
            throw new RegleGestionException("L'heure et les salles de cette épreuve sont fixées : la scolarité doit d'abord les retirer depuis « Examens ».");
        }
        evaluationRepository.delete(e);
        evaluationRepository.flush();
        contexte.tracer("SUPPRESSION_EVALUATION", "Evaluation", id, decrire(cours, e), null);
        return detail(cours);
    }

    private void verifier(Situation s, EpreuveSaisieDto dto, EvaluationUniversitaire actuelle) {
        Cours cours = s.cours();
        TypeEvaluation type = dto.type();
        if (type.isPonderee() != (dto.poids() != null)) {
            throw new RegleGestionException(type.isPonderee() ? "Indiquez le poids de l'épreuve." : "Cette épreuve n'a pas de poids : elle prend celui de l'épreuve remplacée.");
        }
        if ((type == TypeEvaluation.REMPLACEMENT) != (dto.remplaceId() != null)) {
            throw new RegleGestionException("Une épreuve de remplacement indique l'épreuve qu'elle remplace.");
        }
        if (type.isPonderee()) {
            if ((type.isControleContinu() ? cours.poidsControleContinu() : 100 - cours.poidsControleContinu()) == 0) {
                throw new RegleGestionException(type.isControleContinu() ? "Cet EC est noté par le seul examen." : "Cet EC est noté par le seul contrôle continu.");
            }
            int reste = 100 - poids(s, type.isControleContinu(), actuelle);
            if (dto.poids() > reste) {
                throw new RegleGestionException("La somme des poids " + (type.isControleContinu() ? "du contrôle continu" : "de l'examen")
                        + " dépasserait 100 %. " + (reste == 0 ? "Diminuez d'abord le poids d'une autre épreuve." : "Il reste " + reste + " %."));
            }
        }
        verifierDate(cours, type, dto.date());
        if (type == TypeEvaluation.REMPLACEMENT) {
            EvaluationUniversitaire remplacee = s.evaluations().stream().filter(e -> e.getId().equals(dto.remplaceId()) && e.getType().isPonderee()).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Épreuve", dto.remplaceId()));
            if (dto.date().isBefore(remplacee.getDate())) {
                throw new RegleGestionException("Le remplacement se passe après l'épreuve manquée, du " + remplacee.getDate().format(ControlePlanning.DATE) + ".");
            }
            if (actuelle == null && s.evaluations().stream().anyMatch(e -> dto.remplaceId().equals(e.getRemplaceId()))) {
                throw new RegleGestionException("Cette épreuve a déjà un remplacement.");
            }
        }
        if (type == TypeEvaluation.RATTRAPAGE && actuelle == null) {
            if (!s.session(2).isEmpty()) {
                throw new RegleGestionException("L'épreuve de rattrapage de cet EC existe déjà.");
            }
            if (referentielNotes.controle(cours, 1).getStatut() != StatutControle.VERROUILLE) {
                throw new RegleGestionException("Verrouillez d'abord les notes de la première session : la liste de rattrapage en dépend.");
            }
        }
    }

    /** La date appartient à la période du calendrier, si elle y est fixée (PR-16). */
    void verifierDate(Cours cours, TypeEvaluation type, LocalDate date) {
        if (date.isBefore(cours.annee().getDateDebut()) || date.isAfter(cours.annee().getDateFin())) {
            throw new RegleGestionException("La date doit être dans l'année " + cours.annee().getLibelle() + ".");
        }
        if (type == TypeEvaluation.REMPLACEMENT) {
            return;
        }
        TypePeriode periode = type == TypeEvaluation.EXAMEN ? TypePeriode.SESSION_NORMALE : type == TypeEvaluation.RATTRAPAGE ? TypePeriode.RATTRAPAGE : TypePeriode.COURS;
        DatesDto dates = dates(cours, periode);
        if (dates.debut() != null && (date.isBefore(dates.debut()) || date.isAfter(dates.fin()))) {
            String nom = switch (periode) {
                case COURS -> "Un contrôle continu se place pendant les cours";
                case SESSION_NORMALE -> "Un examen se place pendant la session normale";
                case RATTRAPAGE -> "Un rattrapage se place pendant la session de rattrapage";
            };
            throw new RegleGestionException(nom + ", du " + dates.debut().format(ControlePlanning.DATE) + " au " + dates.fin().format(ControlePlanning.DATE) + ".");
        }
    }

    // --- Contrôle (EF-EVA-08) ---

    /** L'enseignant a fini : il ne modifie plus, le responsable contrôle. */
    public CoursDetailDto transmettre(UUID anneeId, UUID ecId, int session) {
        Cours cours = modifiable(referentielNotes.accessible(anneeId, ecId));
        exigerDroitDeSaisie();
        exigerSaisie(cours, session);
        exigerComplet(cours, session);
        ControleNotes controle = referentielNotes.controle(cours, session);
        controle.setStatut(StatutControle.TRANSMIS);
        controle.setTransmisParId(contexte.utilisateurId());
        controle.setTransmisLe(LocalDateTime.now());
        controle.setMotifRenvoi(null);
        controleRepository.saveAndFlush(controle);
        contexte.tracer("TRANSMISSION_NOTES", "Ec", ecId, null, decrire(cours, session));
        alerte.prevenir(Role.RESPONSABLE_PEDAGOGIQUE, "Notes à contrôler", "Les notes de « " + cours.ec().getIntitule() + " » sont transmises.", lien(cours));
        return detail(cours);
    }

    public CoursDetailDto verrouiller(UUID anneeId, UUID ecId, int session) {
        Cours cours = modifiable(referentielNotes.accessible(anneeId, ecId));
        ControleNotes controle = referentielNotes.controle(cours, session);
        if (controle.getStatut() == StatutControle.VERROUILLE) {
            throw new RegleGestionException("Ces notes sont déjà verrouillées.");
        }
        exigerComplet(cours, session);
        controle.setStatut(StatutControle.VERROUILLE);
        controle.setVerrouilleParId(contexte.utilisateurId());
        controle.setVerrouilleLe(LocalDateTime.now());
        controle.setMotifRenvoi(null);
        controleRepository.saveAndFlush(controle);
        contexte.tracer("VERROUILLAGE_NOTES", "Ec", ecId, null, decrire(cours, session));
        leverAnonymat(situation(cours), session);
        return detail(cours);
    }

    /**
     * Les notes verrouillées, les noms reviennent (EF-EVA-04). Le correcteur ne pouvait pas savoir qui avait un justificatif :
     * les absences couvertes par un justificatif accepté deviennent justifiées.
     */
    private void leverAnonymat(Situation s, int session) {
        for (EvaluationUniversitaire e : s.session(session)) {
            OrganisationExamen o = examenRepository.findById(e.getId()).filter(OrganisationExamen::cacheLesNoms).orElse(null);
            if (o == null) {
                continue;
            }
            o.setLeveLe(LocalDateTime.now());
            examenRepository.saveAndFlush(o);
            Map<UUID, NoteUniversitaire> notes = s.notes().getOrDefault(e.getId(), Map.of());
            List<Etudiant> absents = s.etudiants().stream().filter(x -> notes.containsKey(x.id()) && notes.get(x.id()).getEtat() == EtatNote.ABSENT).toList();
            Map<UUID, List<Justificatif>> justificatifs = assiduite.acceptes(absents.stream().map(x -> x.eleve().getId()).toList());
            List<Etudiant> justifies = absents.stream().filter(x -> justificatifs.getOrDefault(x.eleve().getId(), List.of()).stream().anyMatch(j -> j.couvre(e.getDate()))).toList();
            for (Etudiant x : justifies) {
                NoteUniversitaire note = notes.get(x.id());
                note.setEtat(EtatNote.ABSENT_JUSTIFIE);
                note.setVersion(note.getVersion() + 1);
                noteRepository.saveAndFlush(note);
            }
            contexte.tracer("LEVEE_ANONYMAT", "Evaluation", e.getId(), null, decrire(s.cours(), e)
                    + (justifies.isEmpty() ? "" : " ; absences justifiées : " + justifies.stream().map(x -> x.eleve().getMatricule()).collect(Collectors.joining(", "))));
        }
    }

    /** Rend la saisie à l'enseignant. Rouvrir des notes verrouillées revient à la direction. */
    public CoursDetailDto renvoyer(UUID anneeId, UUID ecId, int session, String motif) {
        Cours cours = modifiable(referentielNotes.accessible(anneeId, ecId));
        if (motif == null || motif.isBlank()) {
            throw new RegleGestionException("Indiquez le motif.");
        }
        ControleNotes controle = referentielNotes.controle(cours, session);
        if (controle.getStatut() == StatutControle.SAISIE) {
            throw new RegleGestionException("La saisie de ces notes est déjà ouverte.");
        }
        if (controle.getStatut() == StatutControle.VERROUILLE) {
            contexte.exiger(Droit.JURYS_ROUVRIR, "Rouvrir des notes verrouillées");
            effetsJury.exigerNotesLibres(cours.annee().getId(), cours.formation().getId(), cours.ue().getSemestre());
            if (session == 1 && !situation(cours).session(2).isEmpty()) {
                throw new RegleGestionException("Le rattrapage de cet EC est déjà organisé : passez par une demande de correction.");
            }
        }
        contexte.tracer(controle.getStatut() == StatutControle.VERROUILLE ? "REOUVERTURE_NOTES" : "RENVOI_NOTES", "Ec", ecId, decrire(cours, session), motif.trim());
        controle.setStatut(StatutControle.SAISIE);
        controle.setMotifRenvoi(motif.trim());
        controleRepository.saveAndFlush(controle);
        prevenirEnseignants(cours, "Notes à reprendre", "Les notes de « " + cours.ec().getIntitule() + " » vous sont renvoyées : " + motif.trim());
        return detail(cours);
    }

    /** Rappelle la saisie aux enseignants ; rend le nombre de comptes prévenus. */
    public int relancer(UUID anneeId, UUID ecId) {
        Cours cours = modifiable(referentielNotes.accessible(anneeId, ecId));
        int session = referentielNotes.controle(cours, 1).getStatut() == StatutControle.SAISIE ? 1 : 2;
        exigerSaisie(cours, session);
        int prevenus = prevenirEnseignants(cours, "Notes attendues", "La saisie des notes de « " + cours.ec().getIntitule() + " » n'est pas terminée.");
        if (prevenus == 0) {
            throw new RegleGestionException("Aucun enseignant de ce cours n'a de compte : prévenez-le directement.");
        }
        contexte.tracer("RELANCE_NOTES", "Ec", ecId, null, decrire(cours, session));
        return prevenus;
    }

    private int prevenirEnseignants(Cours cours, String titre, String message) {
        List<Utilisateur> comptes = referentielNotes.enseignants(cours).stream().map(Enseignant::getUtilisateur).filter(Objects::nonNull).toList();
        comptes.forEach(u -> alerte.creer(u, TypeNotificationInterne.NOTE, titre, message, lien(cours)));
        return comptes.size();
    }

    private static String lien(Cours cours) {
        return "/ecole/evaluations/" + cours.annee().getId() + "/" + cours.ec().getId();
    }

    // --- Outils partagés avec la saisie des notes ---

    EvaluationUniversitaire evaluation(UUID id) {
        EvaluationUniversitaire e = evaluationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Épreuve", id));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        return e;
    }

    Situation situation(Cours cours) {
        List<EvaluationUniversitaire> evaluations = evaluationRepository.findByAnneeIdAndEcCodeOrderByDateAscIntituleAsc(cours.annee().getId(), cours.code());
        Map<UUID, Map<UUID, NoteUniversitaire>> notes = noteRepository.findByEvaluationIdIn(evaluations.stream().map(EvaluationUniversitaire::getId).toList()).stream()
                .collect(Collectors.groupingBy(NoteUniversitaire::getEvaluationId, Collectors.toMap(NoteUniversitaire::getInscriptionId, n -> n)));
        return new Situation(cours, referentielNotes.etudiants(cours), evaluations, notes);
    }

    /** Étudiants qui passent l'épreuve ; ceux d'un rattrapage se déduisent des résultats. */
    List<Etudiant> passent(Situation s, EvaluationUniversitaire e) {
        return e.getType() == TypeEvaluation.RATTRAPAGE ? passent(s, e, resultats.repassage(s.cours(), s.etudiants())) : s.passent(e);
    }

    /** Vrai quand la liste de rattrapage ne peut plus changer. */
    boolean repassageConnu(Situation s) {
        return resultats.repassage(s.cours(), s.etudiants()).connus();
    }

    private static List<Etudiant> passent(Situation s, EvaluationUniversitaire e, Repassage repassage) {
        return e.getType() == TypeEvaluation.RATTRAPAGE ? s.etudiants().stream().filter(x -> repassage.inscriptions().contains(x.id())).toList() : s.passent(e);
    }

    EpreuveDto presenter(Situation s, EvaluationUniversitaire e, List<Etudiant> passent) {
        return new EpreuveDto(e.getId(), e.getType(), e.getIntitule(), e.getDate(), e.getPoids(), e.getBareme(), e.getRemplaceId(),
                passee(e), s.remplies(e, passent), passent.size(), doubleRepository.existsById(e.getId()));
    }

    private EpreuveDto presenter(Situation s, EvaluationUniversitaire e, Repassage repassage) {
        return presenter(s, e, passent(s, e, repassage));
    }

    /** Peut écrire des notes : l'enseignant du cours, et le personnel si l'université l'a décidé. */
    boolean peutSaisir() {
        return referentielNotes.estEnseignant() || regles.reglage().isSaisieParPersonnel();
    }

    void exigerDroitDeSaisie() {
        if (!peutSaisir()) {
            throw new RegleGestionException("Dans votre université, seul l'enseignant saisit et transmet ses notes. La direction peut l'ouvrir au personnel dans les règles d'évaluation.");
        }
    }

    CoursNotesDto presenter(Situation s) {
        Cours c = s.cours();
        List<EvaluationUniversitaire> passees = s.session(1).stream().filter(EvaluationUniversitaireService::passee).toList();
        int remplies = 0;
        int attendues = 0;
        ControleNotes session1 = referentielNotes.controle(c, 1);
        int delai = regles.reglage().getDelaiSaisieJours();
        List<LocalDate> limites = new ArrayList<>();
        for (EvaluationUniversitaire e : passees) {
            List<Etudiant> passent = s.passent(e);
            int saisies = s.remplies(e, passent);
            remplies += saisies;
            attendues += passent.size();
            if (saisies < passent.size()) {
                limites.add(e.getDate().plusDays(delai));
            }
        }
        DatesDto examens = dates(c, TypePeriode.SESSION_NORMALE);
        if (session1.getStatut() == StatutControle.SAISIE && !s.etudiants().isEmpty() && examens.fin() != null && examens.fin().isBefore(LocalDate.now())) {
            limites.add(examens.fin().plusDays(delai));
        }
        LocalDate limite = limites.stream().min(LocalDate::compareTo).orElse(null);
        return new CoursNotesDto(c.annee().getId(), c.annee().getLibelle(), c.ec().getId(), c.ec().getCode(), c.ec().getIntitule(),
                c.ue().getCode() + " " + c.ue().getIntitule(), c.formation().getIntitule(), c.ue().getSemestre(), ReferentielNotes.noms(c.groupes()),
                referentielNotes.enseignants(c).stream().map(ReferentielPlanning::nom).toList(), s.etudiants().size(), s.session(1).size(), remplies, attendues,
                limite, limite != null && limite.isBefore(LocalDate.now()), session1.getStatut(), referentielNotes.controle(c, 2).getStatut(),
                manques(s, 1, null));
    }

    private SessionDto session(Situation s, int session, Repassage repassage) {
        ControleNotes controle = referentielNotes.controle(s.cours(), session);
        return new SessionDto(controle.getStatut(), manques(s, session, repassage), contexte.nomComplet(controle.getTransmisParId()), controle.getTransmisLe(),
                contexte.nomComplet(controle.getVerrouilleParId()), controle.getVerrouilleLe(), controle.getMotifRenvoi());
    }

    List<String> manques(Situation s, int session) {
        return manques(s, session, resultats.repassage(s.cours(), s.etudiants()));
    }

    /** Ce qui empêche de transmettre ou de verrouiller. Une case vide n'est jamais prise pour un zéro (EF-EVA-06). */
    private List<String> manques(Situation s, int session, Repassage repassage) {
        List<String> manques = new ArrayList<>();
        if (session == 1) {
            Stream.of(true, false).forEach(controleContinu -> {
                int part = controleContinu ? s.cours().poidsControleContinu() : 100 - s.cours().poidsControleContinu();
                int poids = poids(s, controleContinu, null);
                if (part > 0 && poids != 100) {
                    manques.add(poids == 0 ? (controleContinu ? "Aucune épreuve de contrôle continu n'est créée." : "L'examen n'est pas créé.")
                            : "Les poids " + (controleContinu ? "du contrôle continu" : "de l'examen") + " font " + poids + " % au lieu de 100 %.");
                }
            });
        } else if (s.session(2).isEmpty()) {
            manques.add("L'épreuve de rattrapage n'est pas créée.");
        } else if (!repassage.connus()) {
            manques.add("Les notes de première session des autres EC ne sont pas toutes verrouillées : la liste de rattrapage n'est pas complète.");
        }
        for (EvaluationUniversitaire e : s.session(session)) {
            List<Etudiant> passent = passent(s, e, repassage);
            int vides = passent.size() - s.remplies(e, passent);
            if (!passee(e)) {
                manques.add("« " + e.getIntitule() + " » a lieu le " + e.getDate().format(ControlePlanning.DATE) + ".");
            } else if (sansCopie(e, passent) > 0) {
                manques.add("« " + e.getIntitule() + " » : " + sansCopie(e, passent) + " étudiant(s) sans numéro de copie. La scolarité leur donne une place depuis « Examens ».");
            } else if (vides > 0) {
                manques.add("« " + e.getIntitule() + " » : " + vides + (vides > 1 ? " cases vides." : " case vide."));
            } else if (aHarmoniser(s, e, passent) > 0) {
                manques.add("« " + e.getIntitule() + " » : double correction à finir pour " + aHarmoniser(s, e, passent) + " copie(s).");
            }
        }
        return manques;
    }

    /** Copies notées dont la note n'est pas encore retenue par les deux correcteurs (EF-EVA-10). */
    private long aHarmoniser(Situation s, EvaluationUniversitaire e, List<Etudiant> passent) {
        if (!doubleRepository.existsById(e.getId())) {
            return 0;
        }
        Map<UUID, SecondeNote> secondes = secondeRepository.findByEvaluationId(e.getId()).stream().collect(Collectors.toMap(SecondeNote::getInscriptionId, n -> n));
        Map<UUID, NoteUniversitaire> notes = s.notes().getOrDefault(e.getId(), Map.of());
        return passent.stream().map(Etudiant::id).filter(id -> notes.containsKey(id) && notes.get(id).getEtat() == EtatNote.NOTE)
                .filter(id -> !secondes.containsKey(id) || !secondes.get(id).estHarmonisee(notes.get(id))).count();
    }

    /** Dans un examen anonyme, un étudiant ajouté après coup n'a pas encore de copie, et le correcteur ne le voit pas. */
    private long sansCopie(EvaluationUniversitaire e, List<Etudiant> passent) {
        if (examenRepository.findById(e.getId()).filter(OrganisationExamen::cacheLesNoms).isEmpty()) {
            return 0;
        }
        Set<UUID> places = placeRepository.findByEvaluationIdIn(List.of(e.getId())).stream().map(ExamenPlace::getInscriptionId).collect(Collectors.toSet());
        return passent.stream().filter(x -> !places.contains(x.id())).count();
    }

    private void exigerComplet(Cours cours, int session) {
        Situation s = situation(cours);
        List<String> manques = manques(s, session, resultats.repassage(cours, s.etudiants()));
        if (!manques.isEmpty()) {
            throw new RegleGestionException("Ces notes ne sont pas complètes. " + String.join(" ", manques));
        }
    }

    /** Verrouille le cours pour la transaction, et refuse une année clôturée. */
    Cours modifiable(Cours cours) {
        anneeService.nonCloturee(cours.annee().getId());
        evaluationRepository.verrouiller(cours.annee().getId(), cours.code());
        return cours;
    }

    void exigerSaisie(Cours cours, int session) {
        StatutControle statut = referentielNotes.controle(cours, session).getStatut();
        if (statut != StatutControle.SAISIE) {
            throw new RegleGestionException(statut == StatutControle.VERROUILLE ? "Les notes de cet EC sont verrouillées."
                    : "Les notes de cet EC sont transmises : le responsable pédagogique doit les renvoyer pour les modifier.");
        }
    }

    private static int poids(Situation s, boolean controleContinu, EvaluationUniversitaire sauf) {
        return s.evaluations().stream().filter(e -> e.getType().isPonderee() && e.getType().isControleContinu() == controleContinu)
                .filter(e -> sauf == null || !e.getId().equals(sauf.getId())).mapToInt(EvaluationUniversitaire::getPoids).sum();
    }

    static boolean passee(EvaluationUniversitaire e) {
        return !e.getDate().isAfter(LocalDate.now());
    }

    private DatesDto dates(Cours cours, TypePeriode type) {
        return dates(cours.annee().getId(), cours.formation().getId(), cours.ue().getSemestre(), type);
    }

    DatesDto dates(UUID anneeId, UUID formationId, int semestre, TypePeriode type) {
        PeriodeCoursDto periode = referentiel.periode(anneeId, formationId, semestre, type);
        return periode == null ? new DatesDto(null, null) : new DatesDto(periode.debut(), periode.fin());
    }

    static String nombre(EvaluationUniversitaire e) {
        return e.getBareme().stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String decrire(Cours cours, EvaluationUniversitaire e) {
        return cours.ec().getCode() + " : " + e.getIntitule() + " du " + e.getDate() + ", sur " + nombre(e) + (e.getPoids() == null ? "" : ", poids " + e.getPoids() + " %");
    }

    private static String decrire(Cours cours, int session) {
        return cours.ec().getCode() + " " + cours.annee().getLibelle() + ", session " + session;
    }
}
