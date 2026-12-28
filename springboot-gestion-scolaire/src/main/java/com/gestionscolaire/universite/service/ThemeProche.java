package com.gestionscolaire.universite.service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Compare deux thèmes de mémoire par leurs mots utiles (EF-STG-02). */
final class ThemeProche {

    private static final Set<String> VIDES = Set.of("le", "la", "les", "l", "un", "une", "de", "des", "du", "d", "et", "ou", "en", "au", "aux", "dans", "sur", "pour", "par", "avec",
            "chez", "a", "ce", "ces", "son", "sa", "ses", "leur", "leurs", "qui", "que", "est", "cas", "etude", "analyse", "contribution");

    private ThemeProche() {
    }

    /** Part de mots communs, de 0 à 100. L'ordre, les accents et le pluriel ne comptent pas. */
    static int ressemblance(String a, String b) {
        Set<String> gauche = mots(a);
        Set<String> droite = mots(b);
        if (gauche.isEmpty() || droite.isEmpty()) {
            return 0;
        }
        Set<String> communs = new HashSet<>(gauche);
        communs.retainAll(droite);
        return Math.round(200f * communs.size() / (gauche.size() + droite.size()));
    }

    static String sansAccents(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static Set<String> mots(String theme) {
        return Arrays.stream(sansAccents(theme).split("[^\\p{L}\\p{N}]+")).filter(m -> !m.isEmpty() && !VIDES.contains(m))
                .map(m -> m.length() > 3 && (m.endsWith("s") || m.endsWith("x")) ? m.substring(0, m.length() - 1) : m).collect(Collectors.toSet());
    }
}
