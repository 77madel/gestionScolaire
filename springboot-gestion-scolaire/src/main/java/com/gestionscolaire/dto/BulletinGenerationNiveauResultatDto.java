package com.gestionscolaire.dto;

import java.util.UUID;

/** Résultat de la génération en lot des bulletins d'une classe, dans le cadre d'un niveau entier - cf. NOT-08. */
public record BulletinGenerationNiveauResultatDto(
        UUID classeId,
        String classeNom,
        int nombreGeneres,
        String erreur
) {}
