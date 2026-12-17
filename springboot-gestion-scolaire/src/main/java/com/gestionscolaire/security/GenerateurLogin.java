package com.gestionscolaire.security;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Génère un identifiant de connexion à partir du nom/prénom (ex. "jdupont"), en ajoutant un
 * suffixe numérique tant que le candidat existe déjà - évite d'avoir à inventer et vérifier
 * manuellement un login à chaque création de compte (enseignant, tuteur...).
 */
public final class GenerateurLogin {

    private GenerateurLogin() {
    }

    public static String genererUnique(String prenom, String nom, Predicate<String> existeDeja) {
        String base = normaliser(prenom, nom);
        String candidat = base;
        int suffixe = 1;
        while (existeDeja.test(candidat)) {
            suffixe++;
            candidat = base + suffixe;
        }
        return candidat;
    }

    private static String normaliser(String prenom, String nom) {
        String initialePrenom = (prenom == null || prenom.isBlank()) ? "" : prenom.trim().substring(0, 1);
        String brut = initialePrenom + (nom == null ? "" : nom.trim());
        String sansAccents = Normalizer.normalize(brut, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String nettoye = sansAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return nettoye.isEmpty() ? "utilisateur" : nettoye;
    }
}
