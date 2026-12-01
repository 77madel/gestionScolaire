package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** CRUD administration/enseignant (/api/devoirs) - un enseignant ne gère que ses propres devoirs. */
public record DevoirDto(
        UUID id,
        String titre,
        String consignes,
        UUID matiereId,
        UUID classeId,
        UUID enseignantId,
        UUID anneeScolaireId,
        LocalDateTime dateCreation,
        LocalDateTime dateLimite,
        String nomFichierConsigne,
        boolean aFichierConsigne
) {}
