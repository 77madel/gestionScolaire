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
 * Réservé au rôle plateforme SUPER_ADMIN, pas à l'administrateur d'un établissement : la base est
 * partagée entre tous les établissements, une sauvegarde complète contient donc les données de
 * tous (cf. SecurityConfig : /api/sauvegardes/**, docs/MULTI_ETABLISSEMENT.md).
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
