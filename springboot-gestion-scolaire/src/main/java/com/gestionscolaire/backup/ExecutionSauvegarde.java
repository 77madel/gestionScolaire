package com.gestionscolaire.backup;

import java.time.LocalDateTime;

/** Résultat d'une sauvegarde ou d'une restauration de test. */
public record ExecutionSauvegarde(Type type, LocalDateTime debut, LocalDateTime fin, boolean reussie, String message) {

    public enum Type { SAUVEGARDE, TEST_RESTAURATION }
}
