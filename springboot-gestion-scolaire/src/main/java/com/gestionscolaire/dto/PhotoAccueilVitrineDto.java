package com.gestionscolaire.dto;

import java.util.UUID;

/** Photo du diaporama d'accueil ; chemin sert de clé de cache côté frontend (?v=). */
public record PhotoAccueilVitrineDto(UUID id, String chemin, Integer ordre) {
}
