package com.gestionscolaire.controller;

import com.gestionscolaire.backup.BackupService;
import com.gestionscolaire.dto.SauvegardeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administration des sauvegardes de la base de données - cf. "Sauvegarde &amp; reprise".
 * Réservé à l'administrateur (cf. SecurityConfig : /api/sauvegardes/**).
 */
@RestController
@RequestMapping("/api/sauvegardes")
@RequiredArgsConstructor
public class SauvegardeController {

    private final BackupService backupService;

    @GetMapping
    public List<SauvegardeDto> lister() {
        return backupService.lister();
    }

    /** Déclenche une sauvegarde immédiate (appel synchrone : peut prendre quelques secondes à quelques minutes). */
    @PostMapping
    public SauvegardeDto declencher() {
        return backupService.creerSauvegarde();
    }

    @GetMapping("/{nomFichier}/telecharger")
    public ResponseEntity<byte[]> telecharger(@PathVariable String nomFichier) {
        byte[] contenu = backupService.lireSauvegarde(nomFichier);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("Content-Disposition", "attachment; filename=\"" + nomFichier + "\"")
                .body(contenu);
    }
}
