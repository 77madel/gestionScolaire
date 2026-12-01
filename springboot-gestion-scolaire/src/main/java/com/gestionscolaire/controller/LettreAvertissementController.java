package com.gestionscolaire.controller;

import com.gestionscolaire.dto.GenererLettreAvertissementDto;
import com.gestionscolaire.dto.LettreAvertissementDto;
import com.gestionscolaire.model.LettreAvertissement;
import com.gestionscolaire.service.LettreAvertissementService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Édition et archivage de lettres d'avertissement pour absences répétées, destinées aux parents - cf. ABS-08. */
@RestController
@RequestMapping("/api/lettres-avertissement")
@RequiredArgsConstructor
public class LettreAvertissementController {

    private final LettreAvertissementService lettreAvertissementService;
    private final StorageService storageService;

    /** Texte pré-rempli (modèle établissement + données réelles de l'élève) à proposer à l'édition. */
    @GetMapping("/eleve/{eleveId}/apercu")
    public ApercuLettreDto apercu(@PathVariable UUID eleveId,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return new ApercuLettreDto(lettreAvertissementService.genererApercu(eleveId, debut, fin));
    }

    public record ApercuLettreDto(String contenu) {}

    @PostMapping
    public ResponseEntity<LettreAvertissementDto> generer(@Valid @RequestBody GenererLettreAvertissementDto dto) {
        LettreAvertissement lettre = lettreAvertissementService.generer(
                dto.eleveId(), dto.debut(), dto.fin(), dto.contenu(), dto.saisiParId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(lettre));
    }

    @GetMapping("/eleve/{eleveId}")
    public List<LettreAvertissementDto> findByEleve(@PathVariable UUID eleveId) {
        return lettreAvertissementService.findByEleve(eleveId).stream().map(this::toDto).toList();
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> telechargerPdf(@PathVariable UUID id) {
        LettreAvertissement lettre = lettreAvertissementService.findById(id);
        byte[] pdf = storageService.lire(lettre.getCheminPdf());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"lettre-avertissement.pdf\"")
                .body(pdf);
    }

    private LettreAvertissementDto toDto(LettreAvertissement l) {
        return new LettreAvertissementDto(l.getId(), l.getEleve().getId(),
                l.getClasse() != null ? l.getClasse().getId() : null,
                l.getDateDebut(), l.getDateFin(), l.getAbsencesNonJustifiees(), l.getRetardsNonJustifies(),
                l.getContenu(), l.getSaisiPar().getId(), l.getDateGeneration());
    }
}
