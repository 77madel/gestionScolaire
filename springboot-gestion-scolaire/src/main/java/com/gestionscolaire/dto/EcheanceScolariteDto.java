package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Une échéance (date limite + montant attendu) d'une tranche de scolarité, pour un niveau/année.
 * classeId null = échéancier par défaut du niveau ; renseigné = échéancier propre à cette classe,
 * qui remplace entièrement celui du niveau - cf. EcheanceScolarite.
 */
public record EcheanceScolariteDto(
        UUID id,
        @NotNull UUID niveauId,
        UUID classeId,
        @NotNull UUID anneeScolaireId,
        @NotBlank String libelle,
        @NotNull LocalDate dateEcheance,
        @NotNull @PositiveOrZero BigDecimal montant,
        /** Libellés, pour l'affichage - toujours renvoyés par le backend. */
        String niveauLibelle,
        String classeNom
) {}
