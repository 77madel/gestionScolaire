package com.gestionscolaire.universite.service;

import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.EvaluationUniversitaire;
import com.gestionscolaire.universite.model.ExamenPlace;
import com.gestionscolaire.universite.model.InscriptionUe;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.OrganisationExamen;
import com.gestionscolaire.universite.model.ReglageEvaluation;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeEvaluation;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.EvaluationUniversitaireRepository;
import com.gestionscolaire.universite.repository.ExamenPlaceRepository;
import com.gestionscolaire.universite.repository.InscriptionUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.NoteUniversitaireRepository;
import com.gestionscolaire.universite.repository.OrganisationExamenRepository;
import com.gestionscolaire.universite.repository.ReglageEvaluationRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.service.CalculNotes.Epreuve;
import com.gestionscolaire.universite.service.CalculNotes.EtatUe;
import com.gestionscolaire.universite.service.CalculNotes.NotesEc;
import com.gestionscolaire.universite.service.CalculNotes.NotesUe;
import com.gestionscolaire.universite.service.CalculNotes.ResultatSemestre;
import com.gestionscolaire.universite.service.ResultatNotes.Dossier;
import com.gestionscolaire.universite.web.EvaluationDtos.MonEpreuveDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglageEvaluationDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglesEvaluationDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatEcDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatEtudiantDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatUeDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatsSemestreDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Règles de l'université et moyennes provisoires : elles préparent le jury, qui seul arrête les résultats. */
@Service
@RequiredArgsConstructor
@Transactional
public class ResultatService {

    private final ReglageEvaluationRepository reglageRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final InscriptionUeRepository inscriptionUeRepository;
    private final EvaluationUniversitaireRepository evaluationRepository;
    private final NoteUniversitaireRepository noteRepository;
    private final MaquetteRepository maquetteRepository;
    private final UeRepository ueRepository;
    private final EcRepository ecRepository;
    private final OrganisationExamenRepository examenRepository;
    private final ExamenPlaceRepository placeRepository;
    private final SalleRepository salleRepository;
    private final ReglesNotes regles;
    private final ResultatNotes resultats;
    private final ReferentielNotes referentielNotes;
    private final AssiduiteService assiduiteService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final JustificatifService justificatifService;
    private final UeReconnues ueReconnues;
    private final ContexteUniversite contexte;

    // --- Règles de l'université ---

    @Transactional(readOnly = true)
    public ReglageEvaluationDto reglage() {
        return toDto(regles.reglage());
    }

    /** Valent pour les prochaines maquettes : celles qui existent gardent leurs règles (RG-EVA-12). */
    public ReglageEvaluationDto regler(ReglageEvaluationDto dto) {
        ReglageEvaluation reglage = regles.reglage();
        String avant = decrire(reglage);
        reglage.setRegles(ReglesNotes.verifiees(dto.regles()));
        reglage.setDelaiSaisieJours(dto.delaiSaisieJours());
        reglage.setSaisieParPersonnel(dto.saisieParPersonnel());
        if (dto.ecartCorrecteurs() != null) {
            reglage.setEcartCorrecteurs(dto.ecartCorrecteurs());
        }
        reglage = reglageRepository.save(reglage);
        contexte.tracer("REGLAGE_EVALUATION", "Etablissement", reglage.getEtablissementId(), avant, decrire(reglage));
        return toDto(reglage);
    }

    /** Applique des règles, même pas encore enregistrées, à l'exemple du cahier des charges (6.2.1). */
    @Transactional(readOnly = true)
    public ResultatDto exemple(ReglesEvaluationDto dto) {
        ReglesEvaluation essai = ReglesNotes.verifiees(dto);
        int cc = essai.getPoidsControleContinu();
        List<NotesUe> ues = List.of(
                ue(1, 6, exemple("EC 1.1", 2, "12", "9", cc), exemple("EC 1.2", 1, "8", "11", cc)),
                ue(2, 6, exemple("EC 2.1", 1, "14", "12.5", cc), exemple("EC 2.2", 1, "7", "8", cc)),
                ue(3, 8, exemple("EC 3.1", 2, "10", "7.5", cc), exemple("EC 3.2", 2, "11", "9", cc)),
                ue(4, 10, exemple("EC 4.1", 3, "13", "14", cc), exemple("EC 4.2", 2, "9", "10", cc)));
        return toDto(CalculNotes.semestre(ues, essai, 1), essai);
    }

    private static NotesUe ue(int numero, int credits, NotesEc... ecs) {
        return new NotesUe(UUID.randomUUID(), "UE " + numero, "", credits, List.of(ecs));
    }

    private static NotesEc exemple(String code, int coefficient, String controle, String examen, int poidsControleContinu) {
        return new NotesEc(UUID.randomUUID(), code, "", BigDecimal.valueOf(coefficient), poidsControleContinu, List.of(
                new Epreuve(TypeEvaluation.DEVOIR, 100, BigDecimal.valueOf(20), EtatNote.NOTE, new BigDecimal(controle)),
                new Epreuve(TypeEvaluation.EXAMEN, 100, BigDecimal.valueOf(20), EtatNote.NOTE, new BigDecimal(examen))), null);
    }

    // --- Moyennes provisoires ---

    @Transactional(readOnly = true)
    public ResultatsSemestreDto semestre(UUID anneeId, UUID formationId, int semestre) {
        anneeService.annee(anneeId);
        structureService.formation(formationId);
        List<InscriptionUniversitaire> inscriptions = assiduiteService.inscriptions(anneeId, formationId, semestre);
        Map<UUID, Eleve> eleves = referentielNotes.eleves(inscriptions);
        Map<UUID, Dossier> dossiers = resultats.dossiers(anneeId, semestre, inscriptions);
        Set<String> verrouilles = resultats.verrouilles(anneeId);
        Set<String> ouverts = new TreeSet<>(dossiers.values().stream().flatMap(d -> d.ues().stream()).flatMap(ue -> ue.ecs().stream())
                .map(NotesEc::code).filter(code -> !verrouilles.contains(code.toUpperCase())).toList());
        return new ResultatsSemestreDto(List.copyOf(ouverts), inscriptions.stream().filter(i -> !dossiers.get(i.getId()).ues().isEmpty()).map(i -> {
            Eleve e = eleves.get(i.getEleveId());
            Dossier d = dossiers.get(i.getId());
            return new ResultatEtudiantDto(i.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), toDto(d.resultat(1), d.regles()),
                    d.auRattrapage() ? toDto(d.resultat(2), d.regles()) : null);
        }).sorted(Comparator.comparing(ResultatEtudiantDto::nom, String.CASE_INSENSITIVE_ORDER).thenComparing(ResultatEtudiantDto::prenom, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(ResultatEtudiantDto::matricule)).toList());
    }

    /** Liste de rattrapage à afficher ou à transmettre : seulement les EC à repasser (EF-EVA-12). */
    @Transactional(readOnly = true)
    public PlanningService.Document rattrapage(UUID anneeId, UUID formationId, int semestre) {
        List<List<String>> lignes = new ArrayList<>();
        for (ResultatEtudiantDto e : semestre(anneeId, formationId, semestre).etudiants()) {
            for (ResultatUeDto ue : e.session1().ues()) {
                ue.ecs().stream().filter(ResultatEcDto::aRepasser).forEach(ec -> lignes.add(List.of(ec.code(), ec.intitule(), ue.code(), e.matricule(), e.nom(), e.prenom(),
                        nombre(ec.moyenne()), nombre(ue.moyenne()))));
            }
        }
        lignes.sort(Comparator.comparing((List<String> l) -> l.get(0)).thenComparing(l -> l.get(4), String.CASE_INSENSITIVE_ORDER));
        return new PlanningService.Document("rattrapage-S" + semestre + ".xlsx", ClasseurSimple.generer("Rattrapage",
                List.of("Code EC", "EC", "UE", "Matricule", "Nom", "Prénom", "Moyenne EC", "Moyenne UE"), lignes));
    }

    private static String nombre(BigDecimal moyenne) {
        return moyenne == null ? "" : moyenne.toPlainString().replace('.', ',');
    }

    static ResultatDto toDto(ResultatSemestre r, ReglesEvaluation regles) {
        return new ResultatDto(regles.getArrondi().appliquer(r.moyenne()), r.creditsAcquis(), r.credits(), r.ues().stream().noneMatch(ue -> ue.etat() == EtatUe.INCOMPLETE),
                r.ues().stream().map(ue -> {
                    List<UUID> repasses = CalculNotes.aRepasser(ue, regles);
                    return new ResultatUeDto(ue.notes().id(), ue.notes().code(), ue.notes().intitule(), ue.notes().credits(), regles.getArrondi().appliquer(ue.moyenne()),
                            ue.etat().name(), ue.ecs().stream().map(ec -> new ResultatEcDto(ec.notes().id(), ec.notes().code(), ec.notes().intitule(), ec.notes().coefficient(),
                                    CalculNotes.auCentieme(ec.moyenne()), ec.etat().name(), repasses.contains(ec.notes().id()))).toList());
                }).toList());
    }

    // --- Étudiant ---

    /** Épreuves de l'étudiant connecté, sans aucune note : rien n'est communiqué avant la signature du PV (RG-EVA-11). */
    @Transactional(readOnly = true)
    public List<MonEpreuveDto> mesEpreuves() {
        List<MonEpreuveDto> miennes = new ArrayList<>();
        Map<UUID, OrganisationExamen> examens = examenRepository.findByEtablissementIdAndPublieLeIsNotNull(TenantContext.get()).stream()
                .collect(Collectors.toMap(OrganisationExamen::getEvaluationId, Function.identity()));
        for (InscriptionUniversitaire i : inscriptionRepository.findByEleveId(justificatifService.etudiantConnecte().getId())) {
            if (i.getStatut() != StatutInscription.VALIDEE || anneeService.estCloturee(i.getAnneeId())) {
                continue;
            }
            Set<UUID> choisies = inscriptionUeRepository.findByInscriptionId(i.getId()).stream().map(InscriptionUe::getUeId).collect(Collectors.toSet());
            Map<UUID, Set<String>> dispenses = ueReconnues.dispenses(List.of(i.getId()));
            Map<UUID, Ue> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(i.getMaquetteId()).stream()
                    .filter(ue -> (ue.getSemestre() + 1) / 2 == i.getNiveau() && (ue.getNature() != NatureUe.OPTIONNELLE || choisies.contains(ue.getId()))
                            && !UeReconnues.dispense(dispenses, i.getId(), ue.getCode()))
                    .collect(Collectors.toMap(Ue::getId, Function.identity()));
            Map<String, List<EvaluationUniversitaire>> evaluations = evaluationRepository.findByAnneeIdOrderByDateAscIntituleAsc(i.getAnneeId()).stream()
                    .collect(Collectors.groupingBy(EvaluationUniversitaire::getEcCode));
            Map<UUID, ExamenPlace> places = placeRepository.findByInscriptionIdIn(List.of(i.getId())).stream().filter(p -> examens.containsKey(p.getEvaluationId()))
                    .collect(Collectors.toMap(ExamenPlace::getEvaluationId, Function.identity()));
            var maquette = maquetteRepository.findById(i.getMaquetteId()).orElseThrow();
            ecRepository.findByMaquetteIdOrderByCodeAsc(i.getMaquetteId()).stream().filter(ec -> ues.containsKey(ec.getUeId())).forEach(ec -> {
                int cc = ReferentielNotes.poidsControleContinu(ec, maquette);
                evaluations.getOrDefault(ReferentielNotes.code(ec), List.of()).stream()
                        .filter(e -> e.getType().isPonderee() || e.getType() == TypeEvaluation.REMPLACEMENT && manquee(e, i.getId())
                                || e.getType() == TypeEvaluation.RATTRAPAGE && places.containsKey(e.getId()))
                        .forEach(e -> {
                            ExamenPlace place = places.get(e.getId());
                            OrganisationExamen examen = place == null ? null : examens.get(e.getId());
                            miennes.add(new MonEpreuveDto(ec.getIntitule(), ues.get(ec.getUeId()).getIntitule(), ues.get(ec.getUeId()).getSemestre(), e.getType(),
                                e.getIntitule(), e.getDate(), e.getPoids() == null ? null : Math.round(e.getPoids() * (e.getType().isControleContinu() ? cc : 100 - cc) / 100f),
                                    examen == null ? null : examen.getDebut(), examen == null ? null : examen.getFin(),
                                    place == null ? null : salleRepository.findById(place.getSalleId()).orElseThrow().getNom(), place == null ? null : place.getNumero()));
                        });
            });
        }
        return miennes.stream().sorted(Comparator.comparing(MonEpreuveDto::date).thenComparing(MonEpreuveDto::cours)).toList();
    }

    /** Le remplacement ne concerne que l'étudiant absent, avec une raison, à l'épreuve remplacée. */
    private boolean manquee(EvaluationUniversitaire remplacement, UUID inscriptionId) {
        return noteRepository.findByEvaluationIdIn(List.of(remplacement.getRemplaceId())).stream()
                .anyMatch(n -> n.getInscriptionId().equals(inscriptionId) && n.getEtat() == EtatNote.ABSENT_JUSTIFIE);
    }

    private static ReglageEvaluationDto toDto(ReglageEvaluation r) {
        return new ReglageEvaluationDto(ReglesNotes.toDto(r.getRegles()), r.getDelaiSaisieJours(), r.isSaisieParPersonnel(), r.getEcartCorrecteurs());
    }

    private static String decrire(ReglageEvaluation r) {
        return ReglesNotes.decrire(r.getRegles()) + ", saisie sous " + r.getDelaiSaisieJours() + " jours" + (r.isSaisieParPersonnel() ? ", ouverte au personnel" : "")
                + ", écart entre correcteurs signalé au-delà de " + r.getEcartCorrecteurs().stripTrailingZeros().toPlainString();
    }
}
