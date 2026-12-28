package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Une université vue par le SUPER_ADMIN : des totaux, jamais un étudiant ni une note.
 * etudiants, inscriptionsEnAttente et verse portent sur les années ouvertes, nommées dans annees (null s'il n'y en a pas).
 */
public record FicheUniversiteDto(UUID id, String nom, boolean active, String annees, long etudiants, long inscriptionsEnAttente,
                                 long facultes, long departements, long formations, long enseignants, long comptes, long verse,
                                 LocalDateTime derniereConnexion) {
}
