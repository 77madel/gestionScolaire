package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** CRUD administration/enseignant (/api/cours). */
public record CoursDto(
        UUID id,
        String titre,
        String description,
        UUID matiereId,
        UUID classeId,
        UUID enseignantId,
        UUID anneeScolaireId,
        LocalDateTime dateCreation,
        boolean actif
) {}
