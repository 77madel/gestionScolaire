package com.gestionscolaire.web;

import java.time.LocalDateTime;

/**
 * Format d'erreur uniforme renvoyé par l'API REST.
 */
public record ApiError(
        LocalDateTime horodatage,
        int statut,
        String erreur,
        String message
) {
    public static ApiError of(int statut, String erreur, String message) {
        return new ApiError(LocalDateTime.now(), statut, erreur, message);
    }
}
