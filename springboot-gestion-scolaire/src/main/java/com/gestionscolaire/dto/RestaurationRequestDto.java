package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Confirmation explicite exigée pour restaurer une sauvegarde (écrase les données actuelles de
 * tous les établissements - base partagée) - cf. BackupService.restaurer.
 */
public record RestaurationRequestDto(
        @NotBlank String confirmation
) {}
