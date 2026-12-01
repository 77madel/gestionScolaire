package com.gestionscolaire.controller;

import com.gestionscolaire.dto.SupportDto;
import com.gestionscolaire.model.Support;
import com.gestionscolaire.model.enums.TypeSupport;
import com.gestionscolaire.service.SupportService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** CRUD administration/enseignant des supports d'un chapitre, et téléchargement protégé par JWT. */
@RestController
@RequestMapping("/api/supports")
@RequiredArgsConstructor
public class SupportController {

    private final SupportService supportService;
    private final StorageService storageService;

    @GetMapping("/{id}")
    public SupportDto findById(@PathVariable UUID id) {
        return toDto(supportService.findById(id));
    }

    @GetMapping("/chapitre/{chapitreId}")
    public List<SupportDto> findByChapitre(@PathVariable UUID chapitreId) {
        return supportService.findByChapitre(chapitreId).stream().map(this::toDto).toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SupportDto> ajouter(@RequestParam UUID chapitreId,
                                               @RequestParam String titre,
                                               @RequestParam TypeSupport type,
                                               @RequestParam(required = false) Integer ordre,
                                               @RequestParam(required = false) MultipartFile fichier,
                                               @RequestParam(required = false) String url) {
        Support support = supportService.ajouter(chapitreId, titre, type, ordre, fichier, url);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(support));
    }

    @PutMapping("/{id}")
    public SupportDto renommer(@PathVariable UUID id, @RequestParam String titre,
                                @RequestParam(required = false) Integer ordre) {
        return toDto(supportService.renommer(id, titre, ordre));
    }

    /** Téléchargement protégé par JWT - uniquement pour les supports avec fichier (pas LIEN). */
    @GetMapping("/{id}/fichier")
    public ResponseEntity<byte[]> telecharger(@PathVariable UUID id) {
        Support support = supportService.findById(id);
        if (support.getType() == TypeSupport.LIEN) {
            return ResponseEntity.badRequest().build();
        }
        byte[] contenu = storageService.lire(support.getUrlOuFichier());
        return ResponseEntity.ok()
                .contentType(typeMedia(support.getUrlOuFichier()))
                .header("Content-Disposition", "inline; filename=\"" + support.getNomFichierOriginal() + "\"")
                .body(contenu);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        supportService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private MediaType typeMedia(String chemin) {
        String c = chemin.toLowerCase();
        if (c.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (c.endsWith(".docx")) return MediaType.valueOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        if (c.endsWith(".doc")) return MediaType.valueOf("application/msword");
        if (c.endsWith(".mp4")) return MediaType.valueOf("video/mp4");
        if (c.endsWith(".webm")) return MediaType.valueOf("video/webm");
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private SupportDto toDto(Support s) {
        String urlExterne = s.getType() == TypeSupport.LIEN ? s.getUrlOuFichier() : null;
        return new SupportDto(s.getId(), s.getTitre(), s.getType(), s.getNomFichierOriginal(), urlExterne,
                s.getOrdre(), s.getDateAjout());
    }
}
