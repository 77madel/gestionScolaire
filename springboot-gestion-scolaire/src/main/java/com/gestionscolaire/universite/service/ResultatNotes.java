package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.ControleNotes;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.DecisionJury;
import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.JuryPoint;
import com.gestionscolaire.universite.model.LigneProcesVerbal;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.model.StatutJury;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.NoteUniversitaire;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.model.StatutControle;
import com.gestionscolaire.universite.model.TypeEvaluation;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.ControleNotesRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.NoteUniversitaireRepository;
import com.gestionscolaire.universite.repository.JuryPointRepository;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.repository.LigneProcesVerbalRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.service.CalculNotes.Epreuve;
import com.gestionscolaire.universite.service.CalculNotes.NotesEc;
import com.gestionscolaire.universite.service.CalculNotes.NotesUe;
import com.gestionscolaire.universite.service.CalculNotes.ResultatSemestre;
import com.gestionscolaire.universite.service.CalculNotes.ResultatUe;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Réunit les notes des étudiants et leur applique les règles de leur maquette. */
@Component
@RequiredArgsConstructor
class ResultatNotes {

    private final MaquetteRepository maquetteRepository;
    private final UeRepository ueRepository;
    private final EcRepository ecRepository;
    private final EvaluationUniversitaireRepository evaluationRepository;
    private final NoteUniversitaireRepository noteRepository;
    private final ControleNotesRepository controleRepository;
    private final OrganisationExamenRepository examenRepository;
    private final JuryRepository juryRepository;
    private final JuryPointRepository pointRepository;
    private final ProcesVerbalRepository pvRepository;
    private final LigneProcesVerbalRepository ligneRepository;
    private final ListeAppel listeAppel;
    private final UeReconnues ueReconnues;

    /** Notes d'un étudiant pour un semestre, avec les règles qui s'y appliquent. */
    record Dossier(List<NotesUe> ues, ReglesEvaluation regles) {

        ResultatSemestre resultat(int session) {
            return CalculNotes.semestre(ues, regles, session);
        }

        boolean auRattrapage() {
            return ues.stream().flatMap(ue -> ue.ecs().stream()).anyMatch(ec -> ec.rattrapage() != null);
        }
    }

    /** Étudiants qui repassent un EC. connus : la liste est définitive, tout ce dont elle dépend est verrouillé. */
    record Repassage(Set<UUID> inscriptions, boolean connus) {
    }

    /** Dossiers par inscription. Un étudiant d'une autre année d'études n'y a que les UE où il est noté. */
    Map<UUID, Dossier> dossiers(UUID anneeId, int semestre, Collection<InscriptionUniversitaire> inscriptions) {
        return dossiers(anneeId, semestre, inscriptions, null, null);
    }

    /** Les points de jury comptent une fois le PV signé ; ceux du jury en cours, seulement pour lui. essai : règles à essayer à la place de celles des maquettes. */
    Map<UUID, Dossier> dossiers(UUID anneeId, int semestre, Collection<InscriptionUniversitaire> inscriptions, UUID juryId, ReglesEvaluation essai) {
        if (inscriptions.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<Ue>> uesParMaquette = ueRepository.findByMaquetteIdInAndSemestreOrderByCodeAsc(inscriptions.stream().map(InscriptionUniversitaire::getMaquetteId).collect(Collectors.toSet()), semestre)
                .stream().collect(Collectors.groupingBy(Ue::getMaquetteId));
        Map<UUID, List<Ec>> ecs = ecRepository.findByUeIdInOrderByCodeAsc(uesParMaquette.values().stream().flatMap(List::stream).map(Ue::getId).toList()).stream()
                .collect(Collectors.groupingBy(Ec::getUeId));
        // Seulement ce qui concerne ces étudiants : l'année entière compte des centaines de milliers de notes.
        Map<String, List<EvaluationUniversitaire>> evaluations = evaluationRepository.findByAnneeIdAndEcCodeInOrderByDateAscIntituleAsc(anneeId,
                ecs.values().stream().flatMap(List::stream).map(ReferentielNotes::code).collect(Collectors.toSet())).stream().collect(Collectors.groupingBy(EvaluationUniversitaire::getEcCode));
        Set<UUID> inscrits = inscriptions.stream().map(InscriptionUniversitaire::getId).collect(Collectors.toSet());
        Map<UUID, Map<UUID, NoteUniversitaire>> notes = notes(evaluations.values().stream().flatMap(List::stream).toList(), inscrits);
        Map<UUID, Set<String>> choix = listeAppel.choix(inscrits);
        Map<UUID, Map<String, UeReconnues.UeReconnue>> reconnues = ueReconnues.de(inscriptions);
        Map<String, BigDecimal> points = points(semestre, inscrits, juryId);
        Map<UUID, Dossier> dossiers = new HashMap<>();
        inscriptions.stream().collect(Collectors.groupingBy(InscriptionUniversitaire::getMaquetteId)).forEach((maquetteId, siennes) -> {
            ReglesEvaluation regles = essai != null ? essai : maquetteRepository.findById(maquetteId).orElseThrow().getRegles();
            List<Ue> ues = uesParMaquette.getOrDefault(maquetteId, List.of());
            for (InscriptionUniversitaire i : siennes) {
                Map<UUID, NoteUniversitaire> siens = notes.getOrDefault(i.getId(), Map.of());
                boolean duNiveau = (semestre + 1) / 2 == i.getNiveau();
                dossiers.put(i.getId(), new Dossier(ues.stream()
                        .filter(ue -> ue.getNature() != NatureUe.OPTIONNELLE || choix.getOrDefault(i.getId(), Set.of()).contains(ue.getCode()))
                        .filter(ue -> duNiveau || ecs.getOrDefault(ue.getId(), List.of()).stream()
                                .anyMatch(ec -> evaluations.getOrDefault(ReferentielNotes.code(ec), List.of()).stream().anyMatch(e -> siens.containsKey(e.getId()))))
                        .map(ue -> reconnue(ue, reconnues.getOrDefault(i.getId(), Map.of())).orElseGet(() -> new NotesUe(ue.getId(), ue.getCode(), ue.getIntitule(), ue.getCredits(), ecs.getOrDefault(ue.getId(), List.of()).stream()
                                .map(ec -> notesEc(ec, regles, evaluations.getOrDefault(ReferentielNotes.code(ec), List.of()), siens)).toList(),
                                points.getOrDefault(i.getId() + "/" + ue.getId() + "/1", BigDecimal.ZERO), points.getOrDefault(i.getId() + "/" + ue.getId() + "/2", BigDecimal.ZERO))))
                        .toList(), regles));
            }
        });
        return dossiers;
    }

    private static Optional<NotesUe> reconnue(Ue ue, Map<String, UeReconnues.UeReconnue> reconnues) {
        return Optional.ofNullable(reconnues.get(UeReconnues.cle(ue.getCode()))).map(r -> new NotesUe(ue.getId(), ue.getCode(), ue.getIntitule(), ue.getCredits(), List.of(),
                BigDecimal.ZERO, BigDecimal.ZERO, new CalculNotes.Reconnaissance(r.ue().getMoyenne())));
    }

    /** Par « inscription/UE/session ». */
    private Map<String, BigDecimal> points(int semestre, Set<UUID> inscriptions, UUID juryId) {
        List<JuryPoint> points = pointRepository.findByInscriptionIdIn(inscriptions);
        Map<UUID, Jury> jurys = juryRepository.findAllById(points.stream().map(JuryPoint::getJuryId).distinct().toList()).stream()
                .filter(j -> j.getSemestre() == semestre && (j.getStatut() == StatutJury.SIGNE || j.getId().equals(juryId))).collect(Collectors.toMap(Jury::getId, Function.identity()));
        return points.stream().filter(p -> jurys.containsKey(p.getJuryId()))
                .collect(Collectors.toMap(p -> p.getInscriptionId() + "/" + p.getUeId() + "/" + jurys.get(p.getJuryId()).getSession(), JuryPoint::getPoints));
    }

    private static NotesEc notesEc(Ec ec, ReglesEvaluation regles, List<EvaluationUniversitaire> evaluations, Map<UUID, NoteUniversitaire> notes) {
        Map<UUID, EvaluationUniversitaire> remplacements = evaluations.stream().filter(e -> e.getRemplaceId() != null)
                .collect(Collectors.toMap(EvaluationUniversitaire::getRemplaceId, Function.identity()));
        List<Epreuve> epreuves = evaluations.stream().filter(e -> e.getType().isPonderee()).map(e -> {
            NoteUniversitaire note = notes.get(e.getId());
            EvaluationUniversitaire remplacement = remplacements.get(e.getId());
            NoteUniversitaire autre = remplacement == null || note == null || note.getEtat() != EtatNote.ABSENT_JUSTIFIE ? null : notes.get(remplacement.getId());
            return autre == null || autre.getEtat() == EtatNote.ABSENT_JUSTIFIE ? epreuve(e, e, note) : epreuve(e, remplacement, autre);
        }).toList();
        Epreuve rattrapage = evaluations.stream().filter(e -> e.getType() == TypeEvaluation.RATTRAPAGE && notes.containsKey(e.getId()))
                .findFirst().map(e -> epreuve(e, e, notes.get(e.getId()))).orElse(null);
        return new NotesEc(ec.getId(), ec.getCode(), ec.getIntitule(), ec.getCoefficient(), ReferentielNotes.poidsControleContinu(ec, regles), epreuves, rattrapage);
    }

    /** prevue donne le type et le poids ; passee, celle où l'étudiant a composé, donne le barème. */
    private static Epreuve epreuve(EvaluationUniversitaire prevue, EvaluationUniversitaire passee, NoteUniversitaire note) {
        return new Epreuve(prevue.getType(), prevue.getPoids(), passee.getBareme(), note == null ? null : note.getEtat(), note == null ? null : note.getValeur());
    }

    /** Notes par inscription, puis par épreuve. Celles d'une copie encore anonyme n'y sont pas : la moyenne dirait de qui elle est. */
    private Map<UUID, Map<UUID, NoteUniversitaire>> notes(List<EvaluationUniversitaire> evaluations, Set<UUID> inscriptions) {
        List<UUID> ids = evaluations.stream().map(EvaluationUniversitaire::getId).toList();
        Set<UUID> anonymes = examenRepository.findAllById(ids).stream().filter(OrganisationExamen::cacheLesNoms).map(OrganisationExamen::getEvaluationId).collect(Collectors.toSet());
        return noteRepository.findByEvaluationIdInAndInscriptionIdIn(ids, inscriptions).stream()
                .filter(n -> !anonymes.contains(n.getEvaluationId()))
                .collect(Collectors.groupingBy(NoteUniversitaire::getInscriptionId, Collectors.toMap(NoteUniversitaire::getEvaluationId, Function.identity())));
    }

    /** Étudiants que le jury de première session n'a pas envoyés au rattrapage. */
    private Set<UUID> ecartes(Cours cours) {
        return juryRepository.findByAnneeIdAndFormationIdAndSemestreAndSession(cours.annee().getId(), cours.formation().getId(), cours.ue().getSemestre(), 1).stream()
                .flatMap(j -> pvRepository.findByJuryIdOrderByVersionDesc(j.getId()).stream()).filter(ProcesVerbal::isEnVigueur)
                .flatMap(pv -> ligneRepository.findByPvId(pv.getId()).stream()).filter(l -> l.getDecision() != DecisionJury.RATTRAPAGE)
                .map(LigneProcesVerbal::getInscriptionId).collect(Collectors.toSet());
    }

    /** Codes des EC dont les notes de la session 1 sont verrouillées. */
    Set<String> verrouilles(UUID anneeId) {
        return controleRepository.findByAnneeId(anneeId).stream().filter(c -> c.getSession() == 1 && c.getStatut() == StatutControle.VERROUILLE)
                .map(ControleNotes::getEcCode).collect(Collectors.toSet());
    }

    /**
     * Liste de rattrapage d'un EC (EF-EVA-12). Elle dépend des autres EC de l'UE, et de tout le semestre quand les UE se
     * compensent : un étudiant n'y entre que lorsque ces notes sont verrouillées.
     */
    Repassage repassage(Cours cours, List<Etudiant> etudiants) {
        Set<String> verrouilles = verrouilles(cours.annee().getId());
        Map<UUID, Dossier> dossiers = dossiers(cours.annee().getId(), cours.ue().getSemestre(), etudiants.stream().map(Etudiant::inscription).toList());
        Set<UUID> repassent = new HashSet<>();
        boolean connus = verrouilles.contains(cours.code());
        for (Map.Entry<UUID, Dossier> d : dossiers.entrySet()) {
            for (ResultatUe ue : d.getValue().resultat(1).ues()) {
                NotesEc ec = ue.notes().ecs().stream().filter(e -> e.code().equalsIgnoreCase(cours.ec().getCode())).findFirst().orElse(null);
                if (ec == null) {
                    continue;
                }
                List<NotesUe> utiles = d.getValue().regles().isCompensationEntreUe() ? d.getValue().ues() : List.of(ue.notes());
                if (!utiles.stream().flatMap(u -> u.ecs().stream()).allMatch(e -> verrouilles.contains(e.code().toUpperCase(Locale.ROOT)))) {
                    connus = false;
                } else if (CalculNotes.aRepasser(ue, d.getValue().regles()).contains(ec.id())) {
                    repassent.add(d.getKey());
                }
            }
        }
        repassent.removeAll(ecartes(cours));
        return new Repassage(repassent, connus);
    }
}
