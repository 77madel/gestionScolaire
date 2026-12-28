package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.universite.model.Appel;
import com.gestionscolaire.universite.model.CahierTexte;
import com.gestionscolaire.universite.model.DevoirCours;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.Presence;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.StatutPresence;
import com.gestionscolaire.universite.repository.AppelRepository;
import com.gestionscolaire.universite.repository.CahierTexteRepository;
import com.gestionscolaire.universite.repository.DepotDevoirRepository;
import com.gestionscolaire.universite.repository.DevoirCoursRepository;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.NoteUniversitaireRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.repository.PresenceRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import com.gestionscolaire.universite.web.AccueilEnseignantDtos.AccueilEnseignantDto;
import com.gestionscolaire.universite.web.AccueilEnseignantDtos.CoursAccueilDto;
import com.gestionscolaire.universite.web.AccueilEnseignantDtos.SeanceAccueilDto;
import com.gestionscolaire.universite.web.EvaluationDtos.CoursNotesDto;
import com.gestionscolaire.universite.web.PresenceDtos.SeanceAppelDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Chiffres et tâches de l'enseignant connecté : ses cours, ses groupes et ses séances, jamais ceux des collègues. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccueilEnseignantService {

    private static final int PROCHAINES = 5;
    private static final int JOURS_A_VENIR = 21;

    private final EnseignantRepository enseignantRepository;
    private final SeanceRepository seanceRepository;
    private final AppelRepository appelRepository;
    private final PresenceRepository presenceRepository;
    private final CahierTexteRepository cahierRepository;
    private final DevoirCoursRepository devoirRepository;
    private final DepotDevoirRepository depotRepository;
    private final EvaluationUniversitaireRepository evaluationRepository;
    private final NoteUniversitaireRepository noteRepository;
    private final OrganisationExamenRepository examenRepository;
    private final EvaluationUniversitaireService evaluationService;
    private final AppelService appelService;
    private final ReferentielNotes referentielNotes;
    private final EspaceCours espace;
    private final VueSeances vue;
    private final ContexteUniversite contexte;

    public AccueilEnseignantDto accueil() {
        Enseignant moi = enseignantRepository.findByUtilisateurId(contexte.utilisateurId())
                .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucune fiche d'enseignant. Demandez à la direction de faire le lien."));
        LocalDate jour = LocalDate.now();
        List<Cours> cours = referentielNotes.miens();
        Map<String, List<Etudiant>> etudiants = cours.stream()
                .collect(Collectors.toMap(AccueilEnseignantService::cle, c -> referentielNotes.visibles(c, referentielNotes.etudiants(c))));
        Map<String, CoursNotesDto> notes = evaluationService.miens().stream().collect(Collectors.toMap(n -> n.anneeId() + "/" + n.ecId(), Function.identity()));

        LocalDate lundi = jour.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<SeanceAccueilDto> prochaines = prochaines(moi.getId(), jour);
        return new AccueilEnseignantDto(ReferentielPlanning.nom(moi), moi.getSpecialite(), cours.isEmpty() ? null : cours.get(0).annee().getLibelle(),
                (int) cours.stream().flatMap(c -> espace.siens(c).stream()).map(Groupe::getId).distinct().count(),
                (int) etudiants.values().stream().flatMap(List::stream).map(Etudiant::id).distinct().count(),
                minutes(tenues(moi.getId(), lundi, lundi.plusDays(6))), (int) prochaines.stream().filter(s -> s.seance().debut().toLocalDate().equals(jour)).count(),
                prochaines, cours.stream().map(c -> resumer(c, etudiants.get(cle(c)), notes.get(cle(c)))).toList());
    }

    private static String cle(Cours c) {
        return c.annee().getId() + "/" + c.ec().getId();
    }

    /** Toutes celles d'aujourd'hui, complétées par les suivantes. */
    private List<SeanceAccueilDto> prochaines(UUID enseignantId, LocalDate jour) {
        LocalDateTime maintenant = LocalDateTime.now();
        Map<UUID, SeanceAppelDto> aujourdhui = appelService.lister(jour).stream().collect(Collectors.toMap(s -> s.seance().id(), Function.identity()));
        List<Seance> seances = tenues(enseignantId, jour, jour.plusDays(JOURS_A_VENIR));
        return vue.presenter(seances.subList(0, Math.min(seances.size(), Math.max(PROCHAINES, aujourdhui.size())))).stream().map(s -> {
            SeanceAppelDto a = aujourdhui.get(s.id());
            boolean ouvert = a != null && !maintenant.isBefore(a.ouverture()) && !maintenant.isAfter(a.limite());
            return new SeanceAccueilDto(s, a != null && a.faitLe() != null ? Boolean.TRUE : ouvert ? Boolean.FALSE : null);
        }).toList();
    }

    private List<Seance> tenues(UUID enseignantId, LocalDate du, LocalDate au) {
        return seanceRepository.findByEnseignantIdAndDebutBetweenOrderByDebutAsc(enseignantId, du.atStartOfDay(), au.plusDays(1).atStartOfDay().minusNanos(1000)).stream()
                .filter(s -> s.isPubliee() && s.isOccupe()).toList();
    }

    private CoursAccueilDto resumer(Cours c, List<Etudiant> etudiants, CoursNotesDto notes) {
        LocalDateTime maintenant = LocalDateTime.now();
        List<Seance> seances = espace.sesSeances(c);
        List<Seance> commencees = seances.stream().filter(s -> !s.getDebut().isAfter(maintenant)).toList();
        List<Seance> finies = seances.stream().filter(s -> !s.getFin().isAfter(maintenant)).toList();
        Set<UUID> appelees = appelRepository.findAllById(commencees.stream().map(Seance::getId).toList()).stream().map(Appel::getSeanceId).collect(Collectors.toSet());
        Set<UUID> remplies = cahierRepository.findByAnneeIdAndEcCodeOrderByJourDescCreeLeDesc(c.annee().getId(), c.code()).stream()
                .map(CahierTexte::getSeanceId).filter(Objects::nonNull).collect(Collectors.toSet());
        return new CoursAccueilDto(c.annee().getId(), c.ec().getId(), c.code(), c.ec().getIntitule(), c.formation().getIntitule(), c.ue().getSemestre(),
                ReferentielNotes.noms(espace.siens(c)), etudiants.size(), minutes(finies), minutes(seances), commencees.size(),
                (int) commencees.stream().filter(s -> remplies.contains(s.getId())).count(), (int) finies.stream().filter(s -> !appelees.contains(s.getId())).count(),
                presence(commencees.stream().filter(s -> appelees.contains(s.getId())).toList()), moyenne(c, etudiants),
                notes.remplies(), notes.attendues(), notes.limite(), notes.enRetard(), aCorriger(c));
    }

    private Integer presence(List<Seance> appelees) {
        Map<UUID, Integer> minutes = appelees.stream().collect(Collectors.toMap(Seance::getId, Seance::minutes));
        List<Presence> presences = presenceRepository.findBySeanceIdIn(minutes.keySet()).stream().filter(p -> p.getStatut() != StatutPresence.DISPENSE).toList();
        long suivies = presences.stream().mapToLong(p -> minutes.get(p.getSeanceId())).sum();
        long absentes = presences.stream().filter(p -> p.getStatut() == StatutPresence.ABSENT).mapToLong(p -> minutes.get(p.getSeanceId())).sum();
        return suivies == 0 ? null : (int) Math.round(100d * (suivies - absentes) / suivies);
    }

    private BigDecimal moyenne(Cours c, List<Etudiant> etudiants) {
        Map<UUID, EvaluationUniversitaire> evaluations = evaluationRepository.findByAnneeIdAndEcCodeOrderByDateAscIntituleAsc(c.annee().getId(), c.code()).stream()
                .collect(Collectors.toMap(EvaluationUniversitaire::getId, Function.identity()));
        examenRepository.findAllById(new HashSet<>(evaluations.keySet())).stream().filter(OrganisationExamen::cacheLesNoms).forEach(x -> evaluations.remove(x.getEvaluationId()));
        Set<UUID> siens = etudiants.stream().map(Etudiant::id).collect(Collectors.toSet());
        OptionalDouble moyenne = noteRepository.findByEvaluationIdIn(evaluations.keySet()).stream().filter(n -> n.getEtat() == EtatNote.NOTE && siens.contains(n.getInscriptionId()))
                .mapToDouble(n -> 20 * n.getValeur().doubleValue() / evaluations.get(n.getEvaluationId()).getBareme().doubleValue()).average();
        return moyenne.isEmpty() ? null : BigDecimal.valueOf(moyenne.getAsDouble()).setScale(1, RoundingMode.HALF_UP);
    }

    /** Travaux remis pour ses devoirs, et restés sans réponse. */
    private int aCorriger(Cours c) {
        UUID moi = contexte.utilisateurId();
        List<UUID> devoirs = devoirRepository.findByAnneeIdAndEcCodeOrderByLimiteDesc(c.annee().getId(), c.code()).stream()
                .filter(d -> moi.equals(d.getAuteurId())).map(DevoirCours::getId).toList();
        return (int) depotRepository.findByDevoirIdIn(devoirs).stream().filter(d -> d.getRetour() == null).count();
    }

    private static int minutes(Collection<Seance> seances) {
        return seances.stream().mapToInt(Seance::minutes).sum();
    }
}
