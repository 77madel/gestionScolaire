package com.gestionscolaire.controller;

import com.gestionscolaire.dto.PieceJustificativeDto;
import com.gestionscolaire.model.PieceJustificative;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import com.gestionscolaire.service.PieceJustificativeService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/pieces-justificatives")
@RequiredArgsConstructor
public class PieceJustificativeController {

    private final PieceJustificativeService pieceJustificativeService;
    private final StorageService storageService;

    @GetMapping("/inscription/{inscriptionId}")
    public List<PieceJustificativeDto> findByInscription(@PathVariable UUID inscriptionId) {
        return pieceJustificativeService.findByInscription(inscriptionId).stream().map(this::toDto).toList();
    }

    @PostMapping(value = "/inscription/{inscriptionId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PieceJustificativeDto> uploader(@PathVariable UUID inscriptionId,
                                                            @RequestParam TypePieceJustificative type,
                                                            @RequestParam("fichier") MultipartFile fichier) {
        PieceJustificative piece = pieceJustificativeService.uploader(inscriptionId, type, fichier);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(piece));
    }

    @GetMapping("/{id}/fichier")
    public ResponseEntity<byte[]> telecharger(@PathVariable UUID id) {
        PieceJustificative piece = pieceJustificativeService.findById(id);
        byte[] contenu = storageService.lire(piece.getCheminFichier());
        return ResponseEntity.ok()
                .contentType(typeMedia(piece.getCheminFichier()))
                .header("Content-Disposition", "inline; filename=\"" + piece.getNomFichierOriginal() + "\"")
                .body(contenu);
    }

    @PostMapping("/{id}/controle")
    public PieceJustificativeDto controler(@PathVariable UUID id, @RequestParam com.gestionscolaire.model.enums.StatutPiece statut, @RequestParam(required = false) String motif) {
        return toDto(pieceJustificativeService.controler(id, statut, motif));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        pieceJustificativeService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private MediaType typeMedia(String chemin) {
        String c = chemin.toLowerCase();
        if (c.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (c.endsWith(".png")) return MediaType.IMAGE_PNG;
        return MediaType.IMAGE_JPEG;
    }

    private PieceJustificativeDto toDto(PieceJustificative p) {
        return new PieceJustificativeDto(p.getId(), p.getInscription().getId(), p.getType(),
                p.getNomFichierOriginal(), p.getDateAjout(), p.getStatut(), p.getMotifRefus());
    }
}
