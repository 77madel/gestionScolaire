package com.gestionscolaire.dto;

import java.time.LocalDateTime;

/** Représente un fichier de sauvegarde de la base de données (pg_dump) - cf. "Sauvegarde & reprise". */
public record SauvegardeDto(
        String nomFichier,
        LocalDateTime dateCreation,
        long tailleOctets
) {}
