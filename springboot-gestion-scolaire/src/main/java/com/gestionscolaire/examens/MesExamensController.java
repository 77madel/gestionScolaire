package com.gestionscolaire.examens;

import com.gestionscolaire.dto.ExamensDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Examens, du côté de l'enseignant qui surveille ou corrige, et des familles. */
@RestController
@RequiredArgsConstructor
public class MesExamensController {

    private final CopiesExamen copies;
    private final ExamensFamille famille;

    @GetMapping("/api/mes-examens")
    public MesExamensDto miens() {
        return copies.miens();
    }

    @GetMapping("/api/mes-examens/copies/{epreuve}")
    public CopiesDto copies(@PathVariable UUID epreuve) {
        return copies.miennes(epreuve);
    }

    @PutMapping("/api/mes-examens/copies/{epreuve}")
    public CopiesDto corriger(@PathVariable UUID epreuve, @Valid @RequestBody CopiesSaisieDto dto) {
        return copies.corriger(epreuve, dto);
    }

    @PostMapping("/api/mes-examens/copies/{epreuve}/rendre")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rendre(@PathVariable UUID epreuve) {
        copies.rendre(epreuve);
    }

    @GetMapping("/api/espace-eleve/examens/{eleveId}")
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public List<ExamenFamilleDto> famille(@PathVariable UUID eleveId) {
        return famille.lire(eleveId);
    }
}
