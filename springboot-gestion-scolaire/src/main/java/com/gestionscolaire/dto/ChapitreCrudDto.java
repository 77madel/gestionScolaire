package com.gestionscolaire.dto;

import java.util.UUID;

/** CRUD administration/enseignant (/api/chapitres) - structure plate, pas l'arborescence. */
public record ChapitreCrudDto(
        UUID id,
        String titre,
        Integer ordre,
        UUID coursId,
        UUID chapitreParentId
) {}
