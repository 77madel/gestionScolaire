package com.gestionscolaire.notes;

import com.gestionscolaire.dto.SansInternetDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Notes d'une classe entière : jamais pour un élève ni un parent. */
@RestController
@RequestMapping("/api/notes/feuilles")
@RequiredArgsConstructor
@PreAuthorize("@roles.un('ADMINISTRATEUR','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE')")
public class FeuillesNotesController {

    private final FeuillesNotesService service;

    @GetMapping
    public FeuillesDto lire(@RequestParam(required = false) UUID classeId) {
        return service.lire(classeId);
    }

    @PostMapping("/{evaluationId}")
    public FeuilleEnregistreeDto enregistrer(@PathVariable UUID evaluationId, @Valid @RequestBody FeuilleSaisieDto dto) {
        return service.enregistrer(evaluationId, dto);
    }
}
