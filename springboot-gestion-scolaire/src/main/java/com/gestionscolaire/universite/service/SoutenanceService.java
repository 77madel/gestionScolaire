package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.FonctionJury;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Memoire;
import com.gestionscolaire.universite.model.MembreSoutenance;
import com.gestionscolaire.universite.model.NoteUniversitaire;
import com.gestionscolaire.universite.model.Soutenance;
import com.gestionscolaire.universite.model.StatutMemoire;
import com.gestionscolaire.universite.model.TypeEvaluation;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MembreSoutenanceRepository;
import com.gestionscolaire.universite.repository.MemoireRepository;
import com.gestionscolaire.universite.repository.NoteUniversitaireRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.repository.SoutenanceRepository;
import com.gestionscolaire.universite.service.EvaluationUniversitaireService.Situation;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.web.StageDtos.MembreSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDetailDto;
import com.gestionscolaire.universite.web.StageDtos.NoteSoutenanceDto;
import com.gestionscolaire.universite.web.StageDtos.SoutenanceSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;

/** Soutenances : jury, salle et horaire, puis note reportée dans l'UE et procès-verbal (EF-STG-07 et 08). */
@Service
@RequiredArgsConstructor
@Transactional
public class SoutenanceService {

    private static final BigDecimal VINGT = BigDecimal.valueOf(20);

    private final SoutenanceRepository soutenanceRepository;
    private final MembreSoutenanceRepository membreRepository;
    private final MemoireRepository memoireRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EnseignantRepository enseignantRepository;
    private final EvaluationUniversitaireRepository evaluationRepository;
    private final NoteUniversitaireRepository noteRepository;
    private final OrganisationExamenRepository examenRepository;
    private final EvaluationUniversitaireService evaluationService;
    private final ReferentielNotes referentielNotes;
    private final ReferentielPlanning referentiel;
    private final ReglageStageService reglageService;
    private final ControlePlanning controlePlanning;
    private final EffetsJury effetsJury;
    private final AnneeUniversitaireService anneeService;
    private final PlanningService planningService;
    private final MemoireService memoireService;
    private final VueMemoire vue;
    private final AlertePresence alerte;
    private final ContexteUniversite contexte;

    // --- Planification ---

    public MemoireDetailDto planifier(UUID id, SoutenanceSaisieDto dto) {
        Memoire m = vue.accessible(id, true);
        if (m.getStatut() != StatutMemoire.AUTORISE) {
            throw new RegleGestionException(m.getStatut() == StatutMemoire.SOUTENU ? "Ce mémoire est déjà soutenu." : "La soutenance doit d'abord être autorisée.");
        }
        AnneeScolaire annee = anneeService.nonCloturee(inscriptionRepository.findById(m.getInscriptionId()).orElseThrow().getAnneeId());
        if (dto.jour().isBefore(annee.getDateDebut()) || dto.jour().isAfter(annee.getDateFin())) {
            throw new RegleGestionException("La date doit être dans l'année " + annee.getLibelle() + ".");
        }
        if (!dto.fin().isAfter(dto.debut())) {
            throw new RegleGestionException("La soutenance doit finir après son début.");
        }
        LocalDateTime debut = dto.jour().atTime(dto.debut());
        LocalDateTime fin = dto.jour().atTime(dto.fin());
        List<Enseignant> enseignants = jury(dto.jury());
        Salle salle = referentiel.salle(dto.salleId());
        contexte.verrouiller("examens");
        controlePlanning.verifierSoutenance(enseignants, salle, m.getInscriptionId(), debut, fin, id);

        Soutenance s = soutenanceRepository.findById(id).orElseGet(() -> Soutenance.builder().memoireId(id).build());
        String avant = s.getSalleId() == null ? null : decrire(s, referentiel.salle(s.getSalleId()));
        s.setSalleId(salle.getId());
        s.setDebut(debut);
        s.setFin(fin);
        soutenanceRepository.saveAndFlush(s);
        membreRepository.deleteAllInBatch(membreRepository.findByMemoireIdInOrderByPosition(List.of(id)));
        membreRepository.saveAllAndFlush(IntStream.range(0, dto.jury().size()).mapToObj(n -> {
            MembreSaisieDto x = dto.jury().get(n);
            return MembreSoutenance.builder().memoireId(id).position(n).fonction(x.fonction()).enseignantId(x.enseignantId())
                    .nom(x.enseignantId() == null ? x.nom().trim() : null).build();
        }).toList());
        contexte.tracer("PLANIFICATION_SOUTENANCE", "Memoire", id, avant, decrire(s, salle));
        String quand = "le " + debut.format(ControlePlanning.DATE) + " de " + debut.format(ControlePlanning.HEURE) + " à " + fin.format(ControlePlanning.HEURE) + ", "
                + ReferentielPlanning.nommer(salle) + ".";
        memoireService.informer(m, avant == null ? "Soutenance planifiée" : "Soutenance déplacée", "Vous soutenez " + quand);
        String etudiant = VueMemoire.nom(memoireService.etudiant(m));
        enseignants.stream().map(Enseignant::getUtilisateur).filter(Objects::nonNull).forEach(u -> alerte.creer(u, TypeNotificationInterne.INFO, "Jury de soutenance",
                "Soutenance de " + etudiant + " " + quand, MemoireService.LIEN + "/" + id));
        return vue.detail(m, true);
    }

    private List<Enseignant> jury(List<MembreSaisieDto> membres) {
        int minimum = reglageService.reglage().getJuryMinimum();
        if (membres.size() < minimum) {
            throw new RegleGestionException("Le jury compte au moins " + minimum + " membres.");
        }
        if (membres.stream().filter(x -> x.fonction() == FonctionJury.PRESIDENT).count() != 1) {
            throw new RegleGestionException("Le jury a un président, et un seul.");
        }
        if (membres.stream().anyMatch(x -> (x.enseignantId() == null) == (AdmissionService.vide(x.nom()) == null))) {
            throw new RegleGestionException("Pour chaque membre, choisissez un enseignant ou écrivez le nom d'une personne extérieure.");
        }
        List<UUID> ids = membres.stream().map(MembreSaisieDto::enseignantId).filter(Objects::nonNull).toList();
        if (ids.stream().distinct().count() < ids.size()) {
            throw new RegleGestionException("Un enseignant est choisi deux fois dans le jury.");
        }
        return ids.stream().map(referentiel::enseignantActif).toList();
    }

    /** Annule l'autorisation et la date fixée, tant que le jury n'a pas noté : le mémoire revient à l'encadrement. */
    public MemoireDetailDto retirerAutorisation(UUID id, String motif) {
        Memoire m = vue.accessible(id, true);
        if (m.getStatut() != StatutMemoire.AUTORISE) {
            throw new RegleGestionException(m.getStatut() == StatutMemoire.SOUTENU ? "Ce mémoire est déjà soutenu." : "La soutenance n'est pas autorisée.");
        }
        List<Enseignant> jury = membres(id);
        soutenanceRepository.findById(id).ifPresent(s -> {
            membreRepository.deleteAllInBatch(membreRepository.findByMemoireIdInOrderByPosition(List.of(id)));
            soutenanceRepository.delete(s);
            soutenanceRepository.flush();
        });
        m.setStatut(StatutMemoire.VALIDE);
        m.setAutoriseLe(null);
        m.setAutoriseParId(null);
        m.setDerogation(null);
        memoireRepository.saveAndFlush(m);
        contexte.tracer("RETRAIT_AUTORISATION_SOUTENANCE", "Memoire", id, null, motif.trim());
        memoireService.informer(m, "Soutenance annulée", "Motif : " + motif.trim());
        String etudiant = VueMemoire.nom(memoireService.etudiant(m));
        jury.stream().map(Enseignant::getUtilisateur).filter(Objects::nonNull).forEach(u -> alerte.creer(u, TypeNotificationInterne.INFO, "Soutenance annulée",
                "La soutenance de " + etudiant + " n'a pas lieu à la date prévue.", null));
        return vue.detail(m, true);
    }

    private List<Enseignant> membres(UUID id) {
        return enseignantRepository.findAllById(membreRepository.findByMemoireIdInOrderByPosition(List.of(id)).stream().map(MembreSoutenance::getEnseignantId).filter(Objects::nonNull).toList());
    }

    // --- Note et procès-verbal ---

    /** La note se corrige tant que les notes du cours ne sont pas transmises et que le mémoire n'est pas archivé. */
    public MemoireDetailDto noter(UUID id, NoteSoutenanceDto dto) {
        Memoire m = vue.accessible(id, true);
        Soutenance s = soutenanceRepository.findById(id).orElseThrow(() -> new RegleGestionException("La soutenance n'est pas encore planifiée."));
        if (!vue.droits(m).noter()) {
            throw new RegleGestionException(m.getTransmisLe() != null ? "Ce mémoire est déjà à la bibliothèque." : "Le président du jury saisit la note.");
        }
        if (s.getDebut().isAfter(LocalDateTime.now())) {
            throw new RegleGestionException("La soutenance a lieu le " + s.getDebut().format(ControlePlanning.DATE) + " à " + s.getDebut().format(ControlePlanning.HEURE)
                    + " : la note se saisit ensuite.");
        }
        String avant = s.getNote() == null ? null : s.getNumero() + " : " + s.getNote();
        // Lus avant d'écrire : la base refuse une note sans numéro ni épreuve.
        UUID evaluationId = reporter(m, s, dto.note());
        String numero = s.getNumero() != null ? s.getNumero() : contexte.numeroSuivant("PVS", soutenanceRepository::dernierNumero);
        s.setNumero(numero);
        s.setEvaluationId(evaluationId);
        s.setNote(dto.note());
        s.setObservations(AdmissionService.vide(dto.observations()));
        s.setNoteLe(LocalDateTime.now());
        s.setNoteParId(contexte.utilisateurId());
        soutenanceRepository.saveAndFlush(s);
        m.setStatut(StatutMemoire.SOUTENU);
        memoireRepository.saveAndFlush(m);
        contexte.tracer("NOTE_SOUTENANCE", "Memoire", id, avant, s.getNumero() + " : " + s.getNote());
        memoireService.informer(m, avant == null ? "Mémoire soutenu" : "Note de soutenance corrigée", "Consultez le résultat, déposez la version finale et donnez votre accord de diffusion.");
        return vue.detail(m, true);
    }

    /** Écrit la note dans l'épreuve du cours choisi, et rend cette épreuve. */
    private UUID reporter(Memoire m, Soutenance s, BigDecimal note) {
        InscriptionUniversitaire i = inscriptionRepository.findById(m.getInscriptionId()).orElseThrow();
        Cours cours = evaluationService.modifiable(referentielNotes.cours(anneeService.annee(i.getAnneeId()), referentiel.ec(m.getEcId())));
        evaluationService.exigerSaisie(cours, 1);
        effetsJury.exigerNotesLibres(i.getAnneeId(), cours.formation().getId(), cours.ue().getSemestre());
        Situation situation = evaluationService.situation(cours);
        if (situation.etudiants().stream().noneMatch(e -> e.id().equals(i.getId()))) {
            throw new RegleGestionException("L'étudiant ne suit pas « " + cours.ec().getIntitule() + " » cette année : vérifiez son inscription aux UE.");
        }
        EvaluationUniversitaire e = s.getEvaluationId() != null ? evaluationService.evaluation(s.getEvaluationId()) : epreuve(cours, situation, s.getDebut().toLocalDate());
        NoteUniversitaire n = situation.notes().getOrDefault(e.getId(), Map.of()).get(i.getId());
        if (n == null) {
            n = NoteUniversitaire.builder().evaluationId(e.getId()).inscriptionId(i.getId()).build();
        } else if (s.getEvaluationId() == null) {
            throw new RegleGestionException("Une note est déjà saisie pour cet étudiant en « " + cours.ec().getIntitule() + " », épreuve « " + e.getIntitule() + " » : effacez-la d'abord.");
        }
        n.setEtat(EtatNote.NOTE);
        n.setValeur(note.multiply(e.getBareme()).divide(VINGT, 2, RoundingMode.HALF_UP));
        n.setVersion(n.getVersion() + 1);
        n.setSaisieLe(LocalDateTime.now());
        n.setSaisieParId(contexte.utilisateurId());
        noteRepository.saveAndFlush(n);
        return e.getId();
    }

    /** L'épreuve de soutenance du cours ; elle se crée avec le poids encore libre. À défaut, la seule épreuve prévue. */
    private EvaluationUniversitaire epreuve(Cours cours, Situation situation, LocalDate jour) {
        boolean controleContinu = cours.poidsControleContinu() == 100;
        List<EvaluationUniversitaire> prevues = situation.evaluations().stream().filter(e -> e.getType().isPonderee() && e.getType().isControleContinu() == controleContinu).toList();
        List<EvaluationUniversitaire> soutenances = prevues.stream().filter(e -> ThemeProche.sansAccents(e.getIntitule()).contains("soutenance")).toList();
        int reste = 100 - prevues.stream().mapToInt(EvaluationUniversitaire::getPoids).sum();
        EvaluationUniversitaire e = null;
        if (soutenances.size() == 1) {
            e = soutenances.get(0);
        } else if (soutenances.isEmpty() && reste > 0) {
            e = evaluationRepository.saveAndFlush(EvaluationUniversitaire.builder().anneeId(cours.annee().getId()).ecId(cours.ec().getId()).ecCode(cours.code())
                    .type(controleContinu ? TypeEvaluation.PROJET : TypeEvaluation.EXAMEN).intitule("Soutenance").date(jour).poids(reste).bareme(VINGT).build());
            contexte.tracer("CREATION_EVALUATION", "Evaluation", e.getId(), null, cours.ec().getCode() + " : Soutenance, poids " + reste + " %");
        } else if (soutenances.isEmpty() && prevues.size() == 1) {
            e = prevues.get(0);
        }
        if (e == null) {
            throw new RegleGestionException("« " + cours.ec().getIntitule() + " » a plusieurs épreuves : nommez « Soutenance » celle qui reçoit la note du jury.");
        }
        if (examenRepository.existsById(e.getId())) {
            throw new RegleGestionException("L'épreuve « " + e.getIntitule() + " » est organisée comme un examen en salle : elle ne peut pas recevoir la note de la soutenance.");
        }
        if (e.getDate().isAfter(jour)) {
            e.setDate(jour);
            evaluationRepository.saveAndFlush(e);
        }
        return e;
    }

    @Transactional(readOnly = true)
    public PlanningService.Document procesVerbal(UUID id) {
        MemoireDetailDto detail = vue.detail(vue.accessible(id, false), true);
        if (detail.memoire().statut() != StatutMemoire.SOUTENU) {
            throw new RegleGestionException("Le procès-verbal existe une fois la note saisie.");
        }
        return DocumentStage.procesVerbal(planningService.etablissement(), detail.memoire());
    }

    private static String decrire(Soutenance s, Salle salle) {
        return s.getDebut().format(ControlePlanning.DATE) + " de " + s.getDebut().format(ControlePlanning.HEURE) + " à " + s.getFin().format(ControlePlanning.HEURE) + ", "
                + ReferentielPlanning.nommer(salle);
    }
}
