package com.gestionscolaire.dto;

/**
 * Résultat d'une restauration - cf. BackupService.restaurer. horodatageSauvegardeSecurite est
 * l'horodatage du snapshot pris automatiquement juste avant d'écraser quoi que ce soit : à
 * utiliser pour revenir en arrière (procédure manuelle, cf. docs/SAUVEGARDE_RESTAURATION.md) si
 * la restauration automatique a échoué.
 */
public record RestaurationResultDto(
        boolean succes,
        String message,
        String horodatageSauvegardeSecurite,
        boolean redemarrageAutomatique
) {}
