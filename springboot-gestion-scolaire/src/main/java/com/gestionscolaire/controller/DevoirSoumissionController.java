package com.gestionscolaire.controller;

import com.gestionscolaire.dto.DevoirSoumissionDto;
import com.gestionscolaire.model.DevoirSoumission;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.DevoirSoumissionService;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.util.FichierUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Vue enseignant des soumissions d'un devoir, et correction (note/appréciation/fichier corrigé). */
@RestController
@RequestMapping("/api/devoir-soumissions")
@RequiredArgsConstructor
public class DevoirSoumissionController {

    private final DevoirSoumissionService devoirSoumissionService;
    private final SecurityService securityService;
    private final StorageService storageService;

    @GetMapping("/devoir/{devoirId}")
    public List<DevoirSoumissionDto> findByDevoir(@PathVariable UUID devoirId) {
        return devoirSoumissionService.findByDevoir(devoirId).stream().map(this::toDto).toList();
    }

    @PostMapping(value = "/{id}/corriger", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DevoirSoumissionDto corriger(@PathVariable UUID id,
                                         @RequestParam(required = false) BigDecimal note,
                                         @RequestParam(required = false) String appreciation,
                                         @RequestParam(required = false) MultipartFile fichier) {
        return toDto(devoirSoumissionService.corriger(id, note, appreciation, fichier));
    }

    @GetMapping("/{id}/fichier-reponse")
    public ResponseEntity<byte[]> telechargerReponse(@PathVariable UUID id) {
        DevoirSoumission soumission = devoirSoumissionService.findById(id);
        securityService.verifierProprietaireDevoir(soumission.getDevoir().getEnseignant().getId());
        byte[] contenu = storageService.lire(soumission.getFichierReponse());
        return ResponseEntity.ok()
                .contentType(FichierUtil.typeMedia(soumission.getFichierReponse()))
                .header("Content-Disposition", "inline; filename=\"" + soumission.getNomFichierReponse() + "\"")
                .body(contenu);
    }

    @GetMapping("/{id}/fichier-corrige")
    public ResponseEntity<byte[]> telechargerCorrige(@PathVariable UUID id) {
        DevoirSoumission soumission = devoirSoumissionService.findById(id);
        if (soumission.getFichierCorrige() == null) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(soumission.getFichierCorrige());
        return ResponseEntity.ok()
                .contentType(FichierUtil.typeMedia(soumission.getFichierCorrige()))
                .header("Content-Disposition", "inline; filename=\"" + soumission.getNomFichierCorrige() + "\"")
                .body(contenu);
    }

    private DevoirSoumissionDto toDto(DevoirSoumission s) {
        return new DevoirSoumissionDto(s.getId(), s.getDevoir().getId(), s.getEleve().getId(),
                s.getEleve().getPrenom() + " " + s.getEleve().getNom(), s.getEleve().getMatricule(),
                s.getDateSoumission(), s.getNomFichierReponse(), s.getStatut(), s.getNote(), s.getAppreciation(),
                s.getNomFichierCorrige(), s.getFichierCorrige() != null, s.getDateCorrection());
    }
}
