package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Montants attendus (frais d'inscription + scolarité annuelle) pour un niveau, sur une année
 * scolaire. classeId null = s'applique à tout le niveau ; renseigné = surcharge pour cette classe
 * précise seulement (ex. section bilingue) - cf. GrilleTarifaire.
 */
public record GrilleTarifaireDto(
        UUID id,
        @NotNull UUID niveauId,
        UUID classeId,
        @NotNull UUID anneeScolaireId,
        @NotNull @PositiveOrZero BigDecimal montantFraisInscription,
        @NotNull @PositiveOrZero BigDecimal montantScolariteAnnuelle,
        /** Libellés, pour l'affichage dans la liste - toujours renvoyés par le backend. */
        String niveauLibelle,
        String classeNom
) {}
