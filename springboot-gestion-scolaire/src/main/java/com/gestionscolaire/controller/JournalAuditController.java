package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.JournalAuditDto;
import com.gestionscolaire.model.JournalAudit;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Lecture seule : les entrées sont créées par le système, pas via l'API. */
@RestController
@RequestMapping("/api/journal-audit")
@RequiredArgsConstructor
public class JournalAuditController {

    private final JournalAuditService journalAuditService;

    @GetMapping("/utilisateur/{utilisateurId}")
    public Page<JournalAuditDto> findByUtilisateur(@PathVariable UUID utilisateurId,
                                                     @PageableDefault(size = 20) Pageable pageable) {
        return journalAuditService.findByUtilisateur(utilisateurId, pageable).map(this::toDto);
    }

    @GetMapping("/entite/{entite}/{idEntite}")
    public Page<JournalAuditDto> findByEntite(@PathVariable String entite, @PathVariable UUID idEntite,
                                               @PageableDefault(size = 20) Pageable pageable) {
        return journalAuditService.findByEntite(entite, idEntite, pageable).map(this::toDto);
    }

    /**
     * Vue transversale tous établissements, réservée au SUPER_ADMIN (cf. SecurityConfig) - permet
     * de voir l'activité de n'importe quel établissement, ou de tous à la fois si aucun filtre
     * n'est fourni. Les valeurs modifiées restent dans l'établissement.
     */
    @GetMapping("/plateforme")
    public Page<JournalAuditDto> findPourPlateforme(
            @RequestParam(required = false) UUID etablissementId,
            @RequestParam(required = false) UUID utilisateurId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entiteConcernee,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime depuis,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime jusqua,
            @PageableDefault(size = 20) Pageable pageable) {
        return journalAuditService.findPourPlateforme(etablissementId, utilisateurId, action, entiteConcernee,
                depuis, jusqua, pageable).map(JournalAuditDto::pourPlateforme);
    }

    private JournalAuditDto toDto(JournalAudit j) {
        return JournalAuditDto.fromEntity(j);
    }
}
