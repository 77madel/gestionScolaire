package com.gestionscolaire.controller;

import com.gestionscolaire.dto.SortieEleveDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.SortieEleveService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@RestController
@RequestMapping("/api/sorties-eleves")
@RequiredArgsConstructor
public class SortieEleveController {

    private final SortieEleveService sortieEleveService;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final StorageService storageService;

    @GetMapping("/eleve/{eleveId}")
    public SortieEleveDto findByEleve(@PathVariable UUID eleveId) {
        return toDto(sortieEleveService.findByEleve(eleveId));
    }

    @PostMapping
    public ResponseEntity<SortieEleveDto> enregistrer(@Valid @RequestBody SortieEleveDto dto) {
        SortieEleve s = new SortieEleve();
        s.setEleve(eleveRepository.findById(dto.eleveId())
                .orElseThrow(() -> new ResourceNotFoundException("Élève", dto.eleveId())));
        s.setMotif(dto.motif());
        s.setDateSortie(dto.dateSortie());
        if (dto.validePar() != null) {
            utilisateurRepository.findById(dto.validePar()).ifPresent(s::setValidePar);
        }
        SortieEleve enregistree = sortieEleveService.enregistrerSortie(s);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(enregistree));
    }

    @PostMapping(value = "/{id}/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SortieEleveDto uploaderDocument(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(sortieEleveService.uploaderDocument(id, fichier));
    }

    @GetMapping("/{id}/document")
    public ResponseEntity<byte[]> telechargerDocument(@PathVariable UUID id) {
        SortieEleve sortie = sortieEleveService.findById(id);
        if (sortie.getDocumentJustificatif() == null || sortie.getDocumentJustificatif().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(sortie.getDocumentJustificatif());
        return ResponseEntity.ok()
                .contentType(typeMedia(sortie.getDocumentJustificatif()))
                .header("Content-Disposition", "inline; filename=\"" + sortie.getNomFichierOriginal() + "\"")
                .body(contenu);
    }

    private MediaType typeMedia(String chemin) {
        String c = chemin.toLowerCase();
        if (c.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (c.endsWith(".png")) return MediaType.IMAGE_PNG;
        return MediaType.IMAGE_JPEG;
    }

    private SortieEleveDto toDto(SortieEleve s) {
        return new SortieEleveDto(s.getId(), s.getEleve().getId(), s.getMotif(), s.getDateSortie(),
                s.getDocumentJustificatif(), s.getNomFichierOriginal(),
                s.getValidePar() != null ? s.getValidePar().getId() : null);
    }
}
