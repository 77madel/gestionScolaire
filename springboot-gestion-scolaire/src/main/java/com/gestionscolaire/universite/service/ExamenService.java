package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.ExamenPlace;
import com.gestionscolaire.universite.model.ExamenSalle;
import com.gestionscolaire.universite.model.ExamenSurveillant;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.StatutControle;
import com.gestionscolaire.universite.model.TypeEvaluation;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.model.TypePeriode;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.ExamenPlaceRepository;
import com.gestionscolaire.universite.repository.ExamenSalleRepository;
import com.gestionscolaire.universite.repository.ExamenSurveillantRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.NoteUniversitaireRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.service.EvaluationUniversitaireService.Situation;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import com.gestionscolaire.universite.web.ExamenDtos.ExamenDto;
import com.gestionscolaire.universite.web.ExamenDtos.ExamensDto;
import com.gestionscolaire.universite.web.ExamenDtos.OrganisationDto;
import com.gestionscolaire.universite.web.ExamenDtos.OrganisationSaisieDto;
import com.gestionscolaire.universite.web.ExamenDtos.SalleChoixDto;
import com.gestionscolaire.universite.web.ExamenDtos.SalleExamenDto;
import com.gestionscolaire.universite.web.ExamenDtos.SalleSaisieDto;
import com.gestionscolaire.universite.web.ExamenDtos.SurveillanceDto;
import com.gestionscolaire.universite.web.ExamenDtos.SurveillantChoixDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Organise les examens : heure, salles, surveillants, places, convocations et anonymat (EF-EVA-02 à 04). */
@Service
@RequiredArgsConstructor
@Transactional
public class ExamenService {

    /** Sans les signes qui se confondent sur une étiquette : 0 et O, 1 et I, 5 et S, 8 et B. */
    private static final String SIGNES = "234679ACDEFGHJKLMNPQRTUVWXYZ";
    private static final int LONGUEUR_COPIE = 5;
    private static final SecureRandom HASARD = new SecureRandom();

    private final OrganisationExamenRepository examenRepository;
    private final ExamenSalleRepository examenSalleRepository;
    private final ExamenSurveillantRepository surveillantRepository;
    private final ExamenPlaceRepository placeRepository;
    private final EvaluationUniversitaireRepository evaluationRepository;
    private final NoteUniversitaireRepository noteRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EcRepository ecRepository;
    private final SalleRepository salleRepository;
    private final EnseignantRepository enseignantRepository;
    private final EvaluationUniversitaireService evaluationService;
    private final ReferentielNotes referentielNotes;
    private final ReferentielPlanning referentiel;
    private final ControlePlanning controlePlanning;
    private final AnneeUniversitaireService anneeService;
    private final PlanningService planningService;
    private final JustificatifService justificatifService;
    private final EffetsJury effetsJury;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final ContexteUniversite contexte;

    /** Un examen et ceux qui le passent. connus est faux tant que la liste de rattrapage n'est pas définitive. */
    private record Examen(Cours cours, EvaluationUniversitaire evaluation, List<Etudiant> etudiants, boolean connus) {

        Set<UUID> ids() {
            return etudiants.stream().map(Etudiant::id).collect(Collectors.toSet());
        }
    }

    // --- Lecture ---

    @Transactional(readOnly = true)
    public ExamensDto semestre(UUID anneeId, UUID formationId, int semestre) {
        List<ExamenDto> examens = new ArrayList<>();
        Set<String> sansExamen = new TreeSet<>();
        for (Cours cours : referentielNotes.semestre(anneeId, formationId, semestre)) {
            Situation s = evaluationService.situation(cours);
            List<EvaluationUniversitaire> siens = s.evaluations().stream().filter(e -> !e.getType().isControleContinu()).toList();
            if (cours.poidsControleContinu() < 100 && !s.etudiants().isEmpty() && siens.stream().noneMatch(e -> e.getType() == TypeEvaluation.EXAMEN)) {
                sansExamen.add(cours.ec().getCode() + " " + cours.ec().getIntitule());
            }
            siens.forEach(e -> examens.add(presenter(examen(s, e))));
        }
        examens.sort(Comparator.comparing(ExamenDto::date).thenComparing(e -> e.organisation() == null ? LocalDateTime.MAX : e.organisation().debut()).thenComparing(ExamenDto::code));
        UUID etablissementId = TenantContext.get();
        return new ExamensDto(evaluationService.dates(anneeId, formationId, semestre, TypePeriode.SESSION_NORMALE),
                evaluationService.dates(anneeId, formationId, semestre, TypePeriode.RATTRAPAGE), examens, List.copyOf(sansExamen),
                salleRepository.findByEtablissementId(etablissementId).stream().map(x -> new SalleChoixDto(x.getId(), x.getNom(), x.getCapacite()))
                        .sorted(Comparator.comparing(SalleChoixDto::nom)).toList(),
                enseignantRepository.findByEtablissementId(etablissementId).stream().filter(x -> x.getStatut() == StatutCompte.ACTIF)
                        .map(x -> new SurveillantChoixDto(x.getId(), ReferentielPlanning.nom(x))).sorted(Comparator.comparing(SurveillantChoixDto::nom)).toList());
    }

    private Examen examen(UUID evaluationId) {
        EvaluationUniversitaire e = evaluationService.evaluation(evaluationId);
        if (e.getType().isControleContinu()) {
            throw new RegleGestionException("Un contrôle continu se passe pendant les cours : il n'a pas de convocation.");
        }
        return examen(evaluationService.situation(referentielNotes.accessible(e.getAnneeId(), e.getEcId())), e);
    }

    private Examen examen(Situation s, EvaluationUniversitaire e) {
        return new Examen(s.cours(), e, evaluationService.passent(s, e), e.getType() != TypeEvaluation.RATTRAPAGE || evaluationService.repassageConnu(s));
    }

    private ExamenDto presenter(Examen x) {
        EvaluationUniversitaire e = x.evaluation();
        OrganisationExamen o = examenRepository.findById(e.getId()).orElse(null);
        boolean notes = noteRepository.existsByEvaluationId(e.getId());
        StatutControle statut = referentielNotes.controle(x.cours(), e.getType().session()).getStatut();
        return new ExamenDto(e.getId(), x.cours().ec().getId(), x.cours().ec().getCode(), x.cours().ec().getIntitule(), e.getIntitule(), e.getType(), e.getDate(),
                x.connus() ? (Integer) x.etudiants().size() : null, o == null ? null : presenter(o),
                statut == StatutControle.SAISIE && !anneeService.estCloturee(e.getAnneeId()), notes, o == null ? List.of() : manques(x, o));
    }

    private OrganisationDto presenter(OrganisationExamen o) {
        List<UUID> id = List.of(o.getEvaluationId());
        Map<UUID, Long> occupees = placeRepository.findByEvaluationIdIn(id).stream().collect(Collectors.groupingBy(ExamenPlace::getSalleId, Collectors.counting()));
        Map<UUID, List<UUID>> surveillants = surveillantRepository.findByEvaluationIdIn(id).stream()
                .collect(Collectors.groupingBy(ExamenSurveillant::getSalleId, Collectors.mapping(ExamenSurveillant::getEnseignantId, Collectors.toList())));
        return new OrganisationDto(o.getDebut(), o.getFin(), o.isAnonyme(), o.isAnonyme() && !o.cacheLesNoms(), o.getPublieLe(),
                examenSalleRepository.findByEvaluationIdIn(id).stream().map(x -> new SalleExamenDto(x.getSalleId(), salle(x.getSalleId()).getNom(), x.getPlaces(),
                        occupees.getOrDefault(x.getSalleId(), 0L).intValue(), surveillants.getOrDefault(x.getSalleId(), List.of())))
                        .sorted(Comparator.comparing(SalleExamenDto::nom)).toList());
    }

    /** Ce qui empêche d'envoyer les convocations. */
    private List<String> manques(Examen x, OrganisationExamen o) {
        List<String> manques = new ArrayList<>();
        Set<UUID> places = placeRepository.findByEvaluationIdIn(List.of(o.getEvaluationId())).stream().map(ExamenPlace::getInscriptionId).collect(Collectors.toSet());
        long sansPlace = x.ids().stream().filter(id -> !places.contains(id)).count();
        if (!x.connus()) {
            manques.add("La liste de rattrapage n'est pas encore complète.");
        }
        if (sansPlace > 0) {
            manques.add(sansPlace == 1 ? "1 étudiant n'a pas de place : enregistrez à nouveau les salles." : sansPlace + " étudiants n'ont pas de place : enregistrez à nouveau les salles.");
        }
        Set<UUID> surveillees = surveillantRepository.findByEvaluationIdIn(List.of(o.getEvaluationId())).stream().map(ExamenSurveillant::getSalleId).collect(Collectors.toSet());
        examenSalleRepository.findByEvaluationIdIn(List.of(o.getEvaluationId())).stream().filter(s -> !surveillees.contains(s.getSalleId()))
                .map(s -> ReferentielPlanning.nommer(salle(s.getSalleId()))).sorted().forEach(nom -> manques.add("Pas de surveillant : " + nom + "."));
        return manques;
    }

    // --- Organisation (EF-EVA-02) ---

    /** Enregistre l'heure et les salles, puis donne une place à chacun. */
    public ExamenDto organiser(UUID evaluationId, OrganisationSaisieDto dto) {
        Examen x = modifiable(evaluationId);
        EvaluationUniversitaire e = x.evaluation();
        // Deux organisations en même temps pourraient prendre la même salle sans se voir.
        contexte.verrouiller("examens");
        if (!x.connus()) {
            throw new RegleGestionException("La liste de rattrapage n'est pas encore complète : verrouillez d'abord les notes de la première session.");
        }
        if (x.etudiants().isEmpty()) {
            throw new RegleGestionException("Aucun étudiant ne passe cette épreuve.");
        }
        OrganisationExamen o = examenRepository.findById(evaluationId).orElse(null);
        LocalDateTime debut = dto.debut().withSecond(0).withNano(0);
        LocalDateTime fin = dto.fin().withSecond(0).withNano(0);
        if (!fin.isAfter(debut) || !fin.toLocalDate().equals(debut.toLocalDate())) {
            throw new RegleGestionException("L'épreuve finit après son début, le même jour.");
        }
        if (noteRepository.existsByEvaluationId(evaluationId) && (o == null || o.isAnonyme() != dto.anonyme() || !o.getDebut().equals(debut) || !o.getFin().equals(fin))) {
            throw new RegleGestionException("Des notes sont déjà saisies : l'heure et l'anonymat ne changent plus.");
        }
        if (!e.getDate().equals(debut.toLocalDate())) {
            evaluationService.verifierDate(x.cours(), e.getType(), debut.toLocalDate());
        }
        verifierSalles(x, dto.salles());
        controler(x, dto, debut, fin);

        String avant = o == null ? null : decrire(x.cours(), o);
        Map<UUID, String> anciennes = o == null || o.getPublieLe() == null ? Map.of() : places(evaluationId, o);
        if (!e.getDate().equals(debut.toLocalDate())) {
            e.setDate(debut.toLocalDate());
            evaluationRepository.saveAndFlush(e);
        }
        if (o == null) {
            o = OrganisationExamen.builder().evaluationId(evaluationId).build();
        }
        o.setDebut(debut);
        o.setFin(fin);
        o.setAnonyme(dto.anonyme());
        o = examenRepository.saveAndFlush(o);
        ranger(x, o, dto.salles());
        contexte.tracer("ORGANISATION_EXAMEN", "Evaluation", evaluationId, avant, decrire(x.cours(), o));
        if (o.getPublieLe() != null) {
            List<String> manques = manques(x, o);
            if (!manques.isEmpty()) {
                throw new RegleGestionException("Les convocations sont déjà envoyées. " + String.join(" ", manques));
            }
            Map<UUID, String> nouvelles = places(evaluationId, o);
            prevenir(x, x.etudiants().stream().filter(s -> !nouvelles.get(s.id()).equals(anciennes.get(s.id()))).toList(), nouvelles, "Convocation modifiée");
        }
        return presenter(x);
    }

    private Examen modifiable(UUID evaluationId) {
        Examen x = examen(evaluationId);
        evaluationService.modifiable(x.cours());
        evaluationService.exigerSaisie(x.cours(), x.evaluation().getType().session());
        return x;
    }

    private void verifierSalles(Examen x, List<SalleSaisieDto> salles) {
        if (salles.stream().map(SalleSaisieDto::salleId).distinct().count() < salles.size()) {
            throw new RegleGestionException("Une salle est choisie deux fois.");
        }
        List<UUID> surveillants = salles.stream().flatMap(s -> s.surveillants().stream()).toList();
        if (new HashSet<>(surveillants).size() < surveillants.size()) {
            throw new RegleGestionException("Un surveillant est choisi deux fois.");
        }
        for (SalleSaisieDto s : salles) {
            Salle salle = referentiel.salle(s.salleId());
            if (s.places() > salle.getCapacite()) {
                throw new RegleGestionException("La " + ReferentielPlanning.nommer(salle) + " n'a que " + salle.getCapacite() + " places.");
            }
        }
        int places = salles.stream().mapToInt(SalleSaisieDto::places).sum();
        if (places < x.etudiants().size()) {
            throw new RegleGestionException("Il y a " + places + " places pour " + x.etudiants().size() + " étudiants : ajoutez une salle.");
        }
    }

    /** Ni salle, ni surveillant, ni étudiant à deux endroits en même temps. */
    private void controler(Examen x, OrganisationSaisieDto dto, LocalDateTime debut, LocalDateTime fin) {
        Set<UUID> salles = dto.salles().stream().map(SalleSaisieDto::salleId).collect(Collectors.toSet());
        List<Enseignant> surveillants = dto.salles().stream().flatMap(s -> s.surveillants().stream()).map(referentiel::enseignantActif).toList();
        controlePlanning.verifierLibres(surveillants, salles, debut, fin);
        Set<UUID> choisis = surveillants.stream().map(Enseignant::getId).collect(Collectors.toSet());
        Map<UUID, OrganisationExamen> autres = examenRepository.chevauchant(TenantContext.get(), debut, fin).stream()
                .filter(o -> !o.getEvaluationId().equals(x.evaluation().getId())).collect(Collectors.toMap(OrganisationExamen::getEvaluationId, Function.identity()));
        examenSalleRepository.findByEvaluationIdIn(autres.keySet()).stream().filter(s -> salles.contains(s.getSalleId())).findFirst().ifPresent(s -> {
            throw new RegleGestionException("La " + ReferentielPlanning.nommer(salle(s.getSalleId())) + " est déjà prise par " + nommer(autres.get(s.getEvaluationId())) + ".");
        });
        surveillantRepository.findByEvaluationIdIn(autres.keySet()).stream().filter(s -> choisis.contains(s.getEnseignantId())).findFirst().ifPresent(s -> {
            throw new RegleGestionException(surveillants.stream().filter(e -> e.getId().equals(s.getEnseignantId())).findFirst().map(ReferentielPlanning::nom).orElse("")
                    + " surveille déjà " + nommer(autres.get(s.getEvaluationId())) + ".");
        });
        Set<UUID> ids = x.ids();
        placeRepository.findByEvaluationIdIn(autres.keySet()).stream().filter(p -> ids.contains(p.getInscriptionId()))
                .collect(Collectors.groupingBy(ExamenPlace::getEvaluationId, Collectors.counting())).entrySet().stream().findFirst().ifPresent(c -> {
                    throw new RegleGestionException((c.getValue() > 1 ? c.getValue() + " étudiants passent" : "Un étudiant passe") + " déjà " + nommer(autres.get(c.getKey()))
                            + " : choisissez une autre heure.");
                });
    }

    /**
     * Place les étudiants par ordre alphabétique, salle après salle. Une fois les convocations envoyées ou des notes saisies,
     * ceux qui ont une place la gardent. Le numéro de copie ne change jamais : l'étiquette est peut-être déjà collée.
     */
    private void ranger(Examen x, OrganisationExamen o, List<SalleSaisieDto> salles) {
        UUID id = o.getEvaluationId();
        List<UUID> examen = List.of(id);
        examenSalleRepository.deleteAllInBatch(examenSalleRepository.findByEvaluationIdIn(examen));
        examenSalleRepository.saveAllAndFlush(salles.stream().map(s -> ExamenSalle.builder().evaluationId(id).salleId(s.salleId()).places(s.places()).build()).toList());
        surveillantRepository.saveAllAndFlush(salles.stream().flatMap(s -> s.surveillants().stream()
                .map(e -> ExamenSurveillant.builder().evaluationId(id).salleId(s.salleId()).enseignantId(e).build())).toList());

        Map<UUID, ExamenPlace> places = placeRepository.findByEvaluationIdIn(examen).stream().collect(Collectors.toMap(ExamenPlace::getInscriptionId, Function.identity()));
        Set<UUID> attendus = x.ids();
        placeRepository.deleteAllInBatch(places.values().stream().filter(p -> !attendus.contains(p.getInscriptionId())).toList());
        places.keySet().retainAll(attendus);
        boolean figees = o.getPublieLe() != null || noteRepository.existsByEvaluationId(id);
        Map<UUID, Integer> tailles = salles.stream().collect(Collectors.toMap(SalleSaisieDto::salleId, SalleSaisieDto::places));
        Set<UUID> gardent = figees ? places.values().stream().filter(p -> p.getNumero() <= tailles.getOrDefault(p.getSalleId(), 0))
                .map(ExamenPlace::getInscriptionId).collect(Collectors.toSet()) : Set.of();
        Set<String> prises = places.values().stream().filter(p -> gardent.contains(p.getInscriptionId())).map(p -> p.getSalleId() + "/" + p.getNumero()).collect(Collectors.toSet());
        Deque<ExamenPlace> libres = new ArrayDeque<>();
        for (SalleSaisieDto s : salles) {
            for (int numero = 1; numero <= s.places(); numero++) {
                if (!prises.contains(s.salleId() + "/" + numero)) {
                    libres.add(ExamenPlace.builder().salleId(s.salleId()).numero(numero).build());
                }
            }
        }
        Set<String> copies = places.values().stream().map(ExamenPlace::getCopie).collect(Collectors.toCollection(HashSet::new));
        List<ExamenPlace> rangees = new ArrayList<>();
        for (Etudiant e : x.etudiants()) {
            if (gardent.contains(e.id())) {
                continue;
            }
            ExamenPlace libre = libres.remove();
            ExamenPlace place = places.getOrDefault(e.id(), ExamenPlace.builder().evaluationId(id).inscriptionId(e.id()).build());
            place.setSalleId(libre.getSalleId());
            place.setNumero(libre.getNumero());
            if (place.getCopie() == null) {
                place.setCopie(copie(copies));
            }
            rangees.add(place);
        }
        placeRepository.saveAllAndFlush(rangees);
    }

    private static String copie(Set<String> prises) {
        String copie;
        do {
            copie = HASARD.ints(LONGUEUR_COPIE, 0, SIGNES.length()).mapToObj(i -> String.valueOf(SIGNES.charAt(i))).collect(Collectors.joining());
        } while (!prises.add(copie));
        return copie;
    }

    /** Envoie les convocations : l'étudiant voit l'heure, sa salle et sa place, le surveillant ses surveillances (EF-EVA-03). */
    public ExamenDto publier(UUID evaluationId) {
        Examen x = modifiable(evaluationId);
        OrganisationExamen o = organisation(evaluationId);
        if (o.getPublieLe() != null) {
            throw new RegleGestionException("Les convocations sont déjà envoyées.");
        }
        if (!o.getDebut().isAfter(LocalDateTime.now())) {
            throw new RegleGestionException("L'épreuve a déjà commencé.");
        }
        if (x.evaluation().getType() == TypeEvaluation.RATTRAPAGE) {
            effetsJury.exigerPremiereSessionPubliee(x.cours().annee().getId(), x.cours().formation().getId(), x.cours().ue().getSemestre());
        }
        List<String> manques = manques(x, o);
        if (!manques.isEmpty()) {
            throw new RegleGestionException(String.join(" ", manques));
        }
        o.setPublieLe(LocalDateTime.now());
        examenRepository.saveAndFlush(o);
        contexte.tracer("PUBLICATION_EXAMEN", "Evaluation", evaluationId, null, decrire(x.cours(), o));
        prevenir(x, x.etudiants(), places(evaluationId, o), "Convocation");
        for (ExamenSurveillant s : surveillantRepository.findByEvaluationIdIn(List.of(evaluationId))) {
            Utilisateur compte = enseignantRepository.findById(s.getEnseignantId()).map(Enseignant::getUtilisateur).orElse(null);
            if (compte != null) {
                alerte.creer(compte, TypeNotificationInterne.INFO, "Surveillance", x.cours().ec().getIntitule() + ", " + quand(o) + ", " + ReferentielPlanning.nommer(salle(s.getSalleId())) + ".",
                        "/ecole/evaluations");
            }
        }
        return presenter(x);
    }

    /** Efface l'organisation, pas l'épreuve. */
    public ExamenDto retirer(UUID evaluationId) {
        Examen x = modifiable(evaluationId);
        OrganisationExamen o = organisation(evaluationId);
        if (noteRepository.existsByEvaluationId(evaluationId)) {
            throw new RegleGestionException("Des notes sont déjà saisies : l'organisation reste enregistrée.");
        }
        contexte.tracer("RETRAIT_ORGANISATION_EXAMEN", "Evaluation", evaluationId, decrire(x.cours(), o), null);
        if (o.getPublieLe() != null) {
            x.etudiants().forEach(e -> avertir(e, "Convocation annulée", x.cours().ec().getIntitule() + ", " + quand(o) + " : une nouvelle date vous sera donnée."));
        }
        placeRepository.deleteAllInBatch(placeRepository.findByEvaluationIdIn(List.of(evaluationId)));
        examenRepository.delete(o);
        examenRepository.flush();
        return presenter(x);
    }

    private OrganisationExamen organisation(UUID evaluationId) {
        return examenRepository.findById(evaluationId).orElseThrow(() -> new RegleGestionException("Choisissez d'abord l'heure et les salles."));
    }

    private void prevenir(Examen x, List<Etudiant> etudiants, Map<UUID, String> places, String titre) {
        etudiants.forEach(e -> avertir(e, titre, x.cours().ec().getIntitule() + ", " + places.get(e.id()) + "."));
    }

    private void avertir(Etudiant e, String titre, String message) {
        messagerie.etudiant(e.eleve(), new Messagerie.Avis(TypeMessage.EXAMEN, TypeNotificationInterne.INFO, titre, message, "/espace-eleve/bulletins"));
    }

    /** « le 02/02/2027 de 08:00 à 10:00, Amphi A, place 12 », par inscription. */
    private Map<UUID, String> places(UUID evaluationId, OrganisationExamen o) {
        Map<UUID, String> places = new HashMap<>();
        placeRepository.findByEvaluationIdIn(List.of(evaluationId)).forEach(p -> places.put(p.getInscriptionId(),
                quand(o) + ", " + ReferentielPlanning.nommer(salle(p.getSalleId())) + ", place " + p.getNumero()));
        return places;
    }

    // --- Documents (EF-EVA-03) ---

    /** Feuille d'émargement, une salle par page. Un surveillant n'a que la sienne. */
    @Transactional(readOnly = true)
    public PlanningService.Document emargement(UUID evaluationId, UUID salleId) {
        EvaluationUniversitaire e = evaluationService.evaluation(evaluationId);
        OrganisationExamen o = organisation(evaluationId);
        if (referentielNotes.estEnseignant() && (o.getPublieLe() == null || surveillantRepository.findByEnseignantId(enseignantConnecte()).stream()
                .noneMatch(s -> s.getEvaluationId().equals(evaluationId) && s.getSalleId().equals(salleId)))) {
            throw new ResourceNotFoundException("Examen", evaluationId);
        }
        List<DocumentExamen.Salle> salles = salles(e, o).stream().filter(s -> salleId == null || s.id().equals(salleId)).toList();
        if (salles.isEmpty()) {
            throw new ResourceNotFoundException("Salle", salleId);
        }
        return DocumentExamen.emargement(planningService.etablissement(), titre(e), o, salles);
    }

    @Transactional(readOnly = true)
    public PlanningService.Document etiquettes(UUID evaluationId) {
        EvaluationUniversitaire e = evaluationService.evaluation(evaluationId);
        OrganisationExamen o = organisation(evaluationId);
        return DocumentExamen.etiquettes(titre(e), o, salles(e, o));
    }

    private List<DocumentExamen.Salle> salles(EvaluationUniversitaire e, OrganisationExamen o) {
        List<ExamenPlace> places = placeRepository.findByEvaluationIdIn(List.of(e.getId()));
        Map<UUID, DocumentExamen.Personne> personnes = personnes(places);
        Map<UUID, List<String>> surveillants = surveillantRepository.findByEvaluationIdIn(List.of(e.getId())).stream()
                .collect(Collectors.groupingBy(ExamenSurveillant::getSalleId, Collectors.mapping(s -> nomEnseignant(s.getEnseignantId()), Collectors.toList())));
        return places.stream().collect(Collectors.groupingBy(ExamenPlace::getSalleId)).entrySet().stream().map(s -> {
            Salle salle = salle(s.getKey());
            return new DocumentExamen.Salle(salle.getId(), salle.getNom(), surveillants.getOrDefault(salle.getId(), List.of()),
                    s.getValue().stream().sorted(Comparator.comparingInt(ExamenPlace::getNumero))
                            .map(p -> new DocumentExamen.Place(p.getNumero(), p.getCopie(), personnes.get(p.getInscriptionId()))).toList());
        }).sorted(Comparator.comparing(DocumentExamen.Salle::nom)).toList();
    }

    private Map<UUID, DocumentExamen.Personne> personnes(Collection<ExamenPlace> places) {
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(places.stream().map(ExamenPlace::getInscriptionId).distinct().toList());
        var eleves = referentielNotes.eleves(inscriptions);
        return inscriptions.stream().collect(Collectors.toMap(InscriptionUniversitaire::getId, i -> {
            var eleve = eleves.get(i.getEleveId());
            return new DocumentExamen.Personne(eleve.getMatricule(), eleve.getNom(), eleve.getPrenom());
        }));
    }

    /** Une page par étudiant, avec toutes ses épreuves publiées de la session. */
    @Transactional(readOnly = true)
    public PlanningService.Document convocations(UUID anneeId, UUID formationId, int semestre, int session) {
        Set<String> codes = referentielNotes.semestre(anneeId, formationId, semestre).stream().map(Cours::code).collect(Collectors.toSet());
        List<UUID> epreuves = evaluationRepository.findByAnneeIdOrderByDateAscIntituleAsc(anneeId).stream()
                .filter(e -> codes.contains(e.getEcCode()) && !e.getType().isControleContinu() && e.getType().session() == session).map(EvaluationUniversitaire::getId).toList();
        return convocations(placeRepository.findByEvaluationIdIn(epreuves), "convocations-S" + semestre + ".pdf");
    }

    /** Épreuves à venir de l'étudiant connecté. */
    @Transactional(readOnly = true)
    public PlanningService.Document maConvocation() {
        List<UUID> inscriptions = inscriptionRepository.findByEleveId(justificatifService.etudiantConnecte().getId()).stream().map(InscriptionUniversitaire::getId).toList();
        return convocations(placeRepository.findByInscriptionIdIn(inscriptions).stream()
                .filter(p -> !examenRepository.findById(p.getEvaluationId()).orElseThrow().getFin().isBefore(LocalDate.now().atStartOfDay())).toList(), "convocation.pdf");
    }

    private PlanningService.Document convocations(List<ExamenPlace> places, String nom) {
        Map<UUID, OrganisationExamen> examens = examenRepository.findAllById(places.stream().map(ExamenPlace::getEvaluationId).distinct().toList()).stream()
                .filter(o -> o.getPublieLe() != null).collect(Collectors.toMap(OrganisationExamen::getEvaluationId, Function.identity()));
        List<ExamenPlace> publiees = places.stream().filter(p -> examens.containsKey(p.getEvaluationId())).toList();
        if (publiees.isEmpty()) {
            throw new RegleGestionException("Aucune convocation n'est envoyée pour l'instant.");
        }
        Map<UUID, String> titres = evaluationRepository.findAllById(examens.keySet()).stream().collect(Collectors.toMap(EvaluationUniversitaire::getId, this::titre));
        Map<UUID, DocumentExamen.Personne> personnes = personnes(publiees);
        List<DocumentExamen.Convocation> convocations = publiees.stream().collect(Collectors.groupingBy(ExamenPlace::getInscriptionId)).entrySet().stream()
                .map(c -> new DocumentExamen.Convocation(personnes.get(c.getKey()), c.getValue().stream().map(p -> {
                    OrganisationExamen o = examens.get(p.getEvaluationId());
                    return new DocumentExamen.Passage(titres.get(p.getEvaluationId()), o.getDebut(), o.getFin(), salle(p.getSalleId()).getNom(), p.getNumero());
                }).sorted(Comparator.comparing(DocumentExamen.Passage::debut)).toList()))
                .sorted(Comparator.comparing((DocumentExamen.Convocation c) -> c.personne().nom(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(c -> c.personne().prenom(), String.CASE_INSENSITIVE_ORDER)).toList();
        return DocumentExamen.convocations(planningService.etablissement(), convocations, nom);
    }

    // --- Surveillants ---

    /** Surveillances à venir de l'enseignant connecté. */
    @Transactional(readOnly = true)
    public List<SurveillanceDto> mesSurveillances() {
        UUID enseignantId = enseignantConnecte();
        LocalDateTime aujourdhui = LocalDate.now().atStartOfDay();
        return surveillantRepository.findByEnseignantId(enseignantId).stream().flatMap(s -> {
            OrganisationExamen o = examenRepository.findById(s.getEvaluationId()).orElseThrow();
            if (o.getPublieLe() == null || o.getFin().isBefore(aujourdhui)) {
                return Stream.empty();
            }
            EvaluationUniversitaire e = evaluationService.evaluation(s.getEvaluationId());
            List<UUID> id = List.of(s.getEvaluationId());
            return Stream.of(new SurveillanceDto(e.getId(), s.getSalleId(), ecRepository.findById(e.getEcId()).orElseThrow().getIntitule(), e.getIntitule(),
                    o.getDebut(), o.getFin(), salle(s.getSalleId()).getNom(),
                    (int) placeRepository.findByEvaluationIdIn(id).stream().filter(p -> p.getSalleId().equals(s.getSalleId())).count(),
                    surveillantRepository.findByEvaluationIdIn(id).stream().filter(a -> a.getSalleId().equals(s.getSalleId()) && !a.getEnseignantId().equals(enseignantId))
                            .map(a -> nomEnseignant(a.getEnseignantId())).toList()));
        }).sorted(Comparator.comparing(SurveillanceDto::debut)).toList();
    }

    // --- Outils ---

    private UUID enseignantConnecte() {
        return enseignantRepository.findByUtilisateurId(contexte.utilisateurId()).map(Enseignant::getId)
                .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucune fiche d'enseignant."));
    }

    private Salle salle(UUID id) {
        return salleRepository.findById(id).orElseThrow();
    }

    private String nomEnseignant(UUID id) {
        return enseignantRepository.findById(id).map(ReferentielPlanning::nom).orElse("");
    }

    private String titre(EvaluationUniversitaire e) {
        return ecRepository.findById(e.getEcId()).orElseThrow().getIntitule() + (e.getType() == TypeEvaluation.EXAMEN ? "" : ", " + e.getIntitule().toLowerCase());
    }

    /** « Analyse » (de 08:00 à 10:00). */
    private String nommer(OrganisationExamen o) {
        return "l'épreuve « " + titre(evaluationRepository.findById(o.getEvaluationId()).orElseThrow()) + " », de " + o.getDebut().format(ControlePlanning.HEURE)
                + " à " + o.getFin().format(ControlePlanning.HEURE);
    }

    private static String quand(OrganisationExamen o) {
        return "le " + o.getDebut().format(ControlePlanning.DATE) + " de " + o.getDebut().format(ControlePlanning.HEURE) + " à " + o.getFin().format(ControlePlanning.HEURE);
    }

    private String decrire(Cours cours, OrganisationExamen o) {
        return cours.ec().getCode() + " " + quand(o) + (o.isAnonyme() ? ", copies anonymes" : "") + ", " + examenSalleRepository.findByEvaluationIdIn(List.of(o.getEvaluationId())).stream()
                .map(s -> salle(s.getSalleId()).getNom()).sorted().collect(Collectors.joining(", "));
    }
}
