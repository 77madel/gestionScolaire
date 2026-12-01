package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.JournalAuditDto;
import com.gestionscolaire.model.JournalAudit;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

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

    private JournalAuditDto toDto(JournalAudit j) {
        return new JournalAuditDto(j.getId(), j.getUtilisateur() != null ? j.getUtilisateur().getId() : null,
                j.getAction(), j.getEntiteConcernee(), j.getIdEntite(), j.getAncienneValeur(),
                j.getNouvelleValeur(), j.getDateAction());
    }
}
