package com.gestionscolaire.notes;

import com.gestionscolaire.dto.SansInternetDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/** Notes d'une classe entière : jamais pour un élève ni un parent. */
@RestController
@RequestMapping("/api/notes/feuilles")
@RequiredArgsConstructor
@PreAuthorize("@roles.un('ADMINISTRATEUR','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE')")
public class FeuillesNotesController {

    private final FeuillesNotesService service;
    private final ClasseurNotesService classeurs;

    @GetMapping
    public FeuillesDto lire(@RequestParam(required = false) UUID classeId) {
        return service.lire(classeId);
    }

    @PostMapping("/{evaluationId}")
    public FeuilleEnregistreeDto enregistrer(@PathVariable UUID evaluationId, @Valid @RequestBody FeuilleSaisieDto dto) {
        return service.enregistrer(evaluationId, dto);
    }

    @GetMapping("/{evaluationId}/excel")
    public ResponseEntity<byte[]> modele(@PathVariable UUID evaluationId) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header("Content-Disposition", "attachment; filename=\"notes.xlsx\"").body(classeurs.modele(evaluationId));
    }

    @PostMapping(value = "/{evaluationId}/excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public NotesLuesDto lire(@PathVariable UUID evaluationId, @RequestParam MultipartFile fichier) {
        return classeurs.lire(evaluationId, fichier);
    }

    @GetMapping("/fiche-vierge/{classeId}")
    public ResponseEntity<byte[]> ficheVierge(@PathVariable UUID classeId) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header("Content-Disposition", "inline; filename=\"fiche-de-notes.pdf\"").body(classeurs.ficheVierge(classeId));
    }
}
