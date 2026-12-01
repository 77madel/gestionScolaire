package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Carte d'un cours dans la liste "Mes cours" (espace élève). */
public record CoursListeDto(
        UUID id,
        String titre,
        String description,
        String matiere,
        String matiereCode,
        String enseignantNomComplet,
        String enseignantPhoto,
        int nbChapitres,
        int nbSupports,
        LocalDateTime dateCreation
) {}
