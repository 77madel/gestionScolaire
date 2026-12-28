package com.gestionscolaire.universite.service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Grandes listes d'étudiants : filtrées et coupées en pages par le serveur (ENF-PER-04). */
final class PageListe {

    static final int TAILLE = 50;

    private PageListe() {
    }

    /** Une page au-delà de la dernière est vide. */
    static <T> List<T> page(List<T> lignes, int page) {
        long debut = Math.max(0L, page) * TAILLE;
        return debut >= lignes.size() ? List.of() : lignes.subList((int) debut, (int) Math.min(debut + TAILLE, lignes.size()));
    }

    /** Vrai aussi pour « prénom nom » ; une recherche vide garde tout. */
    static boolean correspond(String recherche, String nom, String prenom, String matricule) {
        return recherche == null || recherche.isBlank()
                || (nom + " " + prenom + " " + nom + " " + matricule).toLowerCase(Locale.ROOT).contains(recherche.trim().toLowerCase(Locale.ROOT));
    }

    /** Formations présentes dans la liste, par intitulé : le choix proposé par le filtre. */
    static <T> Map<UUID, String> formations(List<T> lignes, Function<T, UUID> id, Function<T, String> intitule) {
        return lignes.stream().collect(Collectors.toMap(id, intitule, (a, b) -> a)).entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.naturalOrder()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, java.util.LinkedHashMap::new));
    }
}
