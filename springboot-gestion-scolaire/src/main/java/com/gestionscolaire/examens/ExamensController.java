package com.gestionscolaire.examens;

import com.gestionscolaire.dto.ExamensDtos.*;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import com.gestionscolaire.web.Telechargement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Examens de l'école, du côté du personnel. */
@RestController
@RequestMapping("/api/examens")
@RequiredArgsConstructor
public class ExamensController {

    private final SessionsExamen sessions;
    private final DossiersExamen dossiers;
    private final ProgrammeExamen programme;
    private final CopiesExamen copies;
    private final DocumentsExamen documents;

    @GetMapping
    public List<SessionDto> lister(@RequestParam UUID anneeScolaireId) {
        return sessions.lister(anneeScolaireId);
    }

    @GetMapping("/choix")
    public ChoixSessionDto choix(@RequestParam UUID anneeScolaireId) {
        return sessions.choix(anneeScolaireId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionDto creer(@Valid @RequestBody SessionSaisieDto dto) {
        return sessions.creer(dto);
    }

    @PutMapping("/{id}")
    public SessionDto modifier(@PathVariable UUID id, @Valid @RequestBody SessionSaisieDto dto) {
        return sessions.modifier(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        sessions.supprimer(id);
    }

    // --- Candidats ---

    @GetMapping("/{id}/candidats")
    public CandidatsDto candidats(@PathVariable UUID id) {
        return sessions.candidats(id);
    }

    @PostMapping("/{id}/candidats/actualiser")
    public ActualisationDto actualiser(@PathVariable UUID id) {
        return sessions.actualiser(id);
    }

    @PutMapping("/{id}/candidats/{candidat}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void modifierCandidat(@PathVariable UUID id, @PathVariable UUID candidat, @Valid @RequestBody CandidatSaisieDto dto) {
        dossiers.modifier(id, candidat, dto);
    }

    @PostMapping("/{id}/candidats/identites")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void identites(@PathVariable UUID id, @Valid @RequestBody LotDto dto) {
        dossiers.verifierIdentite(id, dto);
    }

    @PostMapping("/{id}/candidats/transmettre")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transmettre(@PathVariable UUID id, @Valid @RequestBody TransmissionDto dto) {
        dossiers.transmettre(id, dto);
    }

    @PostMapping("/{id}/candidats/annuler-transmission")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annulerTransmission(@PathVariable UUID id, @Valid @RequestBody LotDto dto) {
        dossiers.annulerTransmission(id, dto);
    }

    @PutMapping("/{id}/resultats")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resultats(@PathVariable UUID id, @Valid @RequestBody ResultatsSaisieDto dto) {
        dossiers.saisirResultats(id, dto);
    }

    @GetMapping("/{id}/candidats/excel")
    public ResponseEntity<byte[]> excel(@PathVariable UUID id) {
        return Telechargement.reponse("candidats.xlsx", Telechargement.EXCEL, dossiers.excel(id));
    }

    @GetMapping("/{id}/candidats/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return document("candidats", dossiers.pdf(id));
    }

    @GetMapping("/modeles/{type}")
    public ModeleExamenDto modele(@PathVariable TypeSessionExamen type) {
        return dossiers.lireModele(type);
    }

    @PutMapping("/modeles/{type}")
    public ModeleExamenDto ecrireModele(@PathVariable TypeSessionExamen type, @Valid @RequestBody ModeleExamenDto dto) {
        return dossiers.ecrireModele(type, dto);
    }

    // --- Épreuves, salles et surveillants ---

    @GetMapping("/{id}/programme")
    public ProgrammeDto programme(@PathVariable UUID id) {
        return programme.lire(id);
    }

    @PostMapping("/{id}/epreuves")
    public ProgrammeDto ajouter(@PathVariable UUID id, @Valid @RequestBody EpreuveSaisieDto dto) {
        programme.ajouter(id, dto);
        return programme.lire(id);
    }

    @PostMapping("/{id}/epreuves/proposer")
    public ProgrammeDto proposer(@PathVariable UUID id, @Valid @RequestBody ProgrammeAutoDto dto) {
        programme.proposer(id, dto);
        return programme.lire(id);
    }

    @PutMapping("/{id}/epreuves/{epreuve}")
    public ProgrammeDto modifierEpreuve(@PathVariable UUID id, @PathVariable UUID epreuve, @Valid @RequestBody EpreuveSaisieDto dto) {
        programme.modifier(epreuve, dto);
        return programme.lire(id);
    }

    @DeleteMapping("/{id}/epreuves/{epreuve}")
    public ProgrammeDto supprimerEpreuve(@PathVariable UUID id, @PathVariable UUID epreuve) {
        programme.supprimer(epreuve);
        return programme.lire(id);
    }

    @PostMapping("/{id}/salles")
    public ProgrammeDto placer(@PathVariable UUID id, @Valid @RequestBody PlacementDto dto) {
        programme.placer(id, dto);
        return programme.lire(id);
    }

    @PostMapping("/{id}/surveillants/proposer")
    public ProgrammeDto proposerSurveillants(@PathVariable UUID id, @Valid @RequestBody SurveillantsAutoDto dto) {
        programme.proposerSurveillants(id, dto.parSalle());
        return programme.lire(id);
    }

    @PutMapping("/{id}/epreuves/{epreuve}/surveillants")
    public ProgrammeDto surveillants(@PathVariable UUID id, @PathVariable UUID epreuve, @Valid @RequestBody SurveillantsSaisieDto dto) {
        programme.choisirSurveillants(epreuve, dto);
        return programme.lire(id);
    }

    @PostMapping("/{id}/annoncer")
    public ProgrammeDto annoncer(@PathVariable UUID id) {
        programme.publier(id);
        return programme.lire(id);
    }

    // --- Copies et résultats d'un examen blanc ---

    @GetMapping("/epreuves/{epreuve}/copies")
    public CopiesDto copies(@PathVariable UUID epreuve) {
        return copies.copies(epreuve);
    }

    @PutMapping("/epreuves/{epreuve}/copies")
    public CopiesDto noter(@PathVariable UUID epreuve, @Valid @RequestBody CopiesSaisieDto dto) {
        return copies.noter(epreuve, dto);
    }

    @GetMapping("/{id}/resultats")
    public ResultatsBlancDto resultats(@PathVariable UUID id) {
        return copies.resultats(id);
    }

    @PostMapping("/{id}/lever-anonymat")
    public ResultatsBlancDto leverAnonymat(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean malgreTout) {
        copies.leverAnonymat(id, malgreTout);
        return copies.resultats(id);
    }

    @GetMapping("/{id}/resultats/excel")
    public ResponseEntity<byte[]> resultatsExcel(@PathVariable UUID id) {
        return Telechargement.reponse("resultats.xlsx", Telechargement.EXCEL, copies.excel(id));
    }

    // --- Papiers ---

    @GetMapping("/{id}/programme/pdf")
    public ResponseEntity<byte[]> programmePdf(@PathVariable UUID id) {
        return document("programme", documents.programme(id));
    }

    @GetMapping("/{id}/salles/pdf")
    public ResponseEntity<byte[]> sallesPdf(@PathVariable UUID id) {
        return document("salles", documents.salles(id));
    }

    @GetMapping("/{id}/codes/pdf")
    public ResponseEntity<byte[]> codesPdf(@PathVariable UUID id) {
        return document("codes", documents.codes(id));
    }

    @GetMapping("/epreuves/{epreuve}/presences/pdf")
    public ResponseEntity<byte[]> presencesPdf(@PathVariable UUID epreuve) {
        return document("presences", documents.presence(epreuve));
    }

    private static ResponseEntity<byte[]> document(String nom, byte[] pdf) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header("Content-Disposition", "inline; filename=\"" + nom + ".pdf\"").body(pdf);
    }
}
