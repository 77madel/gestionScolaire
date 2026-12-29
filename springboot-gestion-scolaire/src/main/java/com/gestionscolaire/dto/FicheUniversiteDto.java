package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Une université vue par le SUPER_ADMIN : des totaux, jamais un étudiant, une note ou un montant.
 * etudiants et inscriptionsEnAttente portent sur les années ouvertes, nommées dans annees (null s'il n'y en a pas).
 */
public record FicheUniversiteDto(UUID id, String nom, boolean active, String annees, long etudiants, long inscriptionsEnAttente,
                                 long facultes, long departements, long formations, long enseignants, long comptes,
                                 LocalDateTime derniereConnexion) {
}
