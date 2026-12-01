package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Détail d'un cours avec l'arborescence complète des chapitres (triés par ordre). */
public record CoursDetailDto(
        UUID id,
        String titre,
        String description,
        String matiere,
        String matiereCode,
        String classeNom,
        String enseignantNomComplet,
        String enseignantPhoto,
        LocalDateTime dateCreation,
        int nbChapitres,
        int nbSupports,
        List<ChapitreDto> chapitres
) {}
