package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.DoubleCorrectionService;
import com.gestionscolaire.universite.service.EvaluationUniversitaireService;
import com.gestionscolaire.universite.service.NoteUniversitaireService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.ResultatService;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.DoubleCorrectionDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.HarmonisationDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.SecondCorrecteurDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.SecondeEpreuveDto;
import com.gestionscolaire.universite.web.DoubleCorrectionDtos.SecondeFeuilleDto;
import com.gestionscolaire.universite.web.EvaluationDtos.CorrectionDto;
import com.gestionscolaire.universite.web.EvaluationDtos.CoursDetailDto;
import com.gestionscolaire.universite.web.EvaluationDtos.CoursNotesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.DecisionCorrectionDto;
import com.gestionscolaire.universite.web.EvaluationDtos.DemandeCorrectionDto;
import com.gestionscolaire.universite.web.EvaluationDtos.EpreuveSaisieDto;
import com.gestionscolaire.universite.web.EvaluationDtos.FeuilleNotesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ImportNotesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.MonEpreuveDto;
import com.gestionscolaire.universite.web.EvaluationDtos.NotesEnregistreesDto;
import com.gestionscolaire.universite.web.EvaluationDtos.NotesSaisieDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglageEvaluationDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglesEvaluationDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatsSemestreDto;
import com.gestionscolaire.universite.web.EvaluationDtos.SessionSaisieDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Règles d'évaluation, épreuves, notes et moyennes provisoires. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class EvaluationUniversitaireController {

    private final EvaluationUniversitaireService evaluations;
    private final NoteUniversitaireService notes;
    private final ResultatService resultats;
    private final DoubleCorrectionService doubles;

    // --- Règles ---

    @GetMapping("/evaluations/reglage")
    public ReglageEvaluationDto reglage() {
        return resultats.reglage();
    }

    @PutMapping("/evaluations/reglage")
    public ReglageEvaluationDto regler(@Valid @RequestBody ReglageEvaluationDto dto) {
        return resultats.regler(dto);
    }

    @PostMapping("/evaluations/reglage/exemple")
    public ResultatDto exemple(@Valid @RequestBody ReglesEvaluationDto dto) {
        return resultats.exemple(dto);
    }

    // --- Cours et épreuves ---

    @GetMapping("/evaluations/mes-cours")
    public List<CoursNotesDto> miens() {
        return evaluations.miens();
    }

    @GetMapping("/evaluations/avancement")
    public List<CoursNotesDto> avancement(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return evaluations.avancement(annee, formation, semestre);
    }

    @GetMapping("/evaluations/cours/{annee}/{ec}")
    public CoursDetailDto cours(@PathVariable UUID annee, @PathVariable UUID ec) {
        return evaluations.detail(annee, ec);
    }

    @PostMapping("/evaluations/cours/{annee}/{ec}/epreuves")
    @ResponseStatus(HttpStatus.CREATED)
    public CoursDetailDto creer(@PathVariable UUID annee, @PathVariable UUID ec, @Valid @RequestBody EpreuveSaisieDto dto) {
        return evaluations.creer(annee, ec, dto);
    }

    @PutMapping("/evaluations/epreuves/{id}")
    public CoursDetailDto modifier(@PathVariable UUID id, @Valid @RequestBody EpreuveSaisieDto dto) {
        return evaluations.modifier(id, dto);
    }

    @DeleteMapping("/evaluations/epreuves/{id}")
    public CoursDetailDto supprimer(@PathVariable UUID id) {
        return evaluations.supprimer(id);
    }

    // --- Contrôle ---

    @PostMapping("/evaluations/cours/{annee}/{ec}/transmettre")
    public CoursDetailDto transmettre(@PathVariable UUID annee, @PathVariable UUID ec, @Valid @RequestBody SessionSaisieDto dto) {
        return evaluations.transmettre(annee, ec, dto.session());
    }

    @PostMapping("/evaluations/cours/{annee}/{ec}/verrouiller")
    public CoursDetailDto verrouiller(@PathVariable UUID annee, @PathVariable UUID ec, @Valid @RequestBody SessionSaisieDto dto) {
        return evaluations.verrouiller(annee, ec, dto.session());
    }

    @PostMapping("/evaluations/cours/{annee}/{ec}/renvoyer")
    public CoursDetailDto renvoyer(@PathVariable UUID annee, @PathVariable UUID ec, @Valid @RequestBody SessionSaisieDto dto) {
        return evaluations.renvoyer(annee, ec, dto.session(), dto.motif());
    }

    @PostMapping("/evaluations/cours/{annee}/{ec}/relancer")
    public int relancer(@PathVariable UUID annee, @PathVariable UUID ec) {
        return evaluations.relancer(annee, ec);
    }

    // --- Notes ---

    @GetMapping("/evaluations/epreuves/{id}/notes")
    public FeuilleNotesDto feuille(@PathVariable UUID id) {
        return notes.feuille(id);
    }

    @PutMapping("/evaluations/epreuves/{id}/notes")
    public NotesEnregistreesDto enregistrer(@PathVariable UUID id, @Valid @RequestBody NotesSaisieDto dto) {
        return notes.enregistrer(id, dto.notes());
    }

    @GetMapping("/evaluations/epreuves/{id}/classeur")
    public ResponseEntity<byte[]> classeur(@PathVariable UUID id) {
        return excel(notes.classeur(id));
    }

    @PostMapping("/evaluations/epreuves/{id}/import")
    public ImportNotesDto importer(@PathVariable UUID id, @RequestParam MultipartFile fichier, @RequestParam boolean appliquer) {
        return notes.importer(id, fichier, appliquer);
    }

    // --- Double correction ---

    @GetMapping("/evaluations/epreuves/{id}/double-correction")
    public DoubleCorrectionDto doubleCorrection(@PathVariable UUID id) {
        return doubles.lire(id);
    }

    @PutMapping("/evaluations/epreuves/{id}/double-correction")
    public DoubleCorrectionDto confier(@PathVariable UUID id, @RequestBody SecondCorrecteurDto dto) {
        return doubles.confier(id, dto.correcteurId());
    }

    @PostMapping("/evaluations/epreuves/{id}/harmonisation")
    public DoubleCorrectionDto harmoniser(@PathVariable UUID id, @Valid @RequestBody HarmonisationDto dto) {
        return doubles.harmoniser(id, dto.notes());
    }

    @GetMapping("/evaluations/mes-secondes-corrections")
    public List<SecondeEpreuveDto> mesSecondesCorrections() {
        return doubles.miennes();
    }

    @GetMapping("/evaluations/mes-secondes-corrections/{id}")
    public SecondeFeuilleDto maSecondeCorrection(@PathVariable UUID id) {
        return doubles.feuille(id);
    }

    @PutMapping("/evaluations/mes-secondes-corrections/{id}")
    public SecondeFeuilleDto noter(@PathVariable UUID id, @Valid @RequestBody HarmonisationDto dto) {
        return doubles.noter(id, dto.notes());
    }

    // --- Corrections ---

    @PostMapping("/evaluations/epreuves/{id}/corrections")
    @ResponseStatus(HttpStatus.CREATED)
    public CorrectionDto demander(@PathVariable UUID id, @Valid @RequestBody DemandeCorrectionDto dto) {
        return notes.demander(id, dto);
    }

    @GetMapping("/evaluations/corrections")
    public List<CorrectionDto> corrections() {
        return notes.corrections();
    }

    @PostMapping("/evaluations/corrections/{id}/decision")
    public CorrectionDto decider(@PathVariable UUID id, @Valid @RequestBody DecisionCorrectionDto dto) {
        return notes.decider(id, dto);
    }

    // --- Moyennes provisoires ---

    @GetMapping("/evaluations/resultats")
    public ResultatsSemestreDto semestre(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return resultats.semestre(annee, formation, semestre);
    }

    @GetMapping("/evaluations/rattrapage")
    public ResponseEntity<byte[]> rattrapage(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return excel(resultats.rattrapage(annee, formation, semestre));
    }

    // --- Étudiant ---

    @GetMapping("/mes-epreuves")
    public List<MonEpreuveDto> mesEpreuves() {
        return resultats.mesEpreuves();
    }

    private static ResponseEntity<byte[]> excel(PlanningService.Document document) {
        return Telechargement.reponse(document.nom(), Telechargement.EXCEL, document.contenu());
    }
}
