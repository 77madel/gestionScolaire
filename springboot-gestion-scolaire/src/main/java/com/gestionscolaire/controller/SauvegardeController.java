package com.gestionscolaire.controller;

import com.gestionscolaire.backup.ExecutionSauvegarde;
import com.gestionscolaire.backup.BackupService;
import com.gestionscolaire.dto.RestaurationRequestDto;
import com.gestionscolaire.dto.RestaurationResultDto;
import com.gestionscolaire.dto.SauvegardeDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.util.List;

/**
 * Administration des sauvegardes (base + fichiers) - cf. "Sauvegarde &amp; reprise".
 * Réservé au rôle plateforme SUPER_ADMIN, pas à l'administrateur d'un établissement : la base est
 * partagée entre tous les établissements, une sauvegarde/restauration complète contient donc les
 * données de tous (cf. SecurityConfig : /api/sauvegardes/**, docs/MULTI_ETABLISSEMENT.md).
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

    /** Téléchargement en flux (jamais chargée entière en mémoire) - storage/ peut grossir sans limite. */
    @GetMapping("/{nomFichierArchive}/telecharger-fichiers")
    public ResponseEntity<FileSystemResource> telechargerFichiers(@PathVariable String nomFichierArchive) {
        Path fichier = backupService.resoudreArchiveFichiers(nomFichierArchive);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(fichier.toFile().length())
                .header("Content-Disposition", "attachment; filename=\"" + nomFichierArchive + "\"")
                .body(new FileSystemResource(fichier));
    }

    /** Vérifie qu'une sauvegarde se restaure, dans une base temporaire : les données actuelles ne changent pas. */
    @PostMapping("/{horodatage}/tester")
    public ExecutionSauvegarde tester(@PathVariable String horodatage) {
        return backupService.testerRestauration(horodatage);
    }

    /** Dernière restauration de test ; 204 s'il n'y en a pas encore eu. */
    @GetMapping("/dernier-test")
    public ResponseEntity<ExecutionSauvegarde> dernierTest() {
        return backupService.derniere(ExecutionSauvegarde.Type.TEST_RESTAURATION).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    /**
     * Restaure la base et les fichiers d'une sauvegarde donnée - écrase les données actuelles de
     * tous les établissements. Un snapshot de sécurité de l'état actuel est pris automatiquement
     * avant toute écriture (cf. BackupService.restaurer).
     */
    @PostMapping("/{horodatage}/restaurer")
    public RestaurationResultDto restaurer(@PathVariable String horodatage, @Valid @RequestBody RestaurationRequestDto dto) {
        return backupService.restaurer(horodatage, dto.confirmation());
    }
}
