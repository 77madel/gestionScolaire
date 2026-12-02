package com.gestionscolaire.security;

import java.util.UUID;

/**
 * Établissement de la requête HTTP en cours (multi-établissement, cf. V32__multi_etablissement.sql).
 * Renseigné par JwtAuthenticationFilter à partir du jeton, ou par un job planifié qui itère
 * manuellement sur plusieurs établissements (cf. BulletinSchedulerJob). ThreadLocal : à nettoyer
 * impérativement après usage (finally) pour éviter toute fuite entre requêtes sur un même thread
 * du pool - une fuite ici attribuerait les données d'un établissement à un autre.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> COURANT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(UUID etablissementId) {
        COURANT.set(etablissementId);
    }

    public static UUID get() {
        return COURANT.get();
    }

    public static void clear() {
        COURANT.remove();
    }
}
