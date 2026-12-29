package com.gestionscolaire.controller;

import com.gestionscolaire.dto.PreinscriptionDtos.*;
import com.gestionscolaire.model.PreinscriptionPiece;
import com.gestionscolaire.model.enums.StatutPreinscription;
import com.gestionscolaire.service.PreinscriptionService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/** Demandes déposées en ligne, vérifiées par le secrétariat. */
@RestController
@RequestMapping("/api/preinscriptions")
@PreAuthorize("hasAnyRole('ADMINISTRATEUR','SECRETARIAT')")
@RequiredArgsConstructor
public class PreinscriptionController {

    private final PreinscriptionService service;
    private final StorageService storageService;

    @GetMapping
    public Page<PreinscriptionDto> lister(@RequestParam(defaultValue = "DEPOSEE") StatutPreinscription statut, @RequestParam(defaultValue = "0") int page) {
        return service.lister(statut, page);
    }

    @PostMapping("/{id}/accepter")
    public Map<String, UUID> accepter(@PathVariable UUID id, @Valid @RequestBody AcceptationDto dto) {
        return Map.of("inscriptionId", service.accepter(id, dto));
    }

    @PostMapping("/{id}/refuser")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refuser(@PathVariable UUID id, @Valid @RequestBody RefusDto dto) {
        service.refuser(id, dto.motif());
    }

    @GetMapping("/pieces/{id}")
    public ResponseEntity<byte[]> piece(@PathVariable UUID id) {
        PreinscriptionPiece piece = service.piece(id);
        String chemin = piece.getCheminFichier();
        MediaType type = chemin.endsWith(".pdf") ? MediaType.APPLICATION_PDF : chemin.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(storageService.lire(chemin));
    }
}
