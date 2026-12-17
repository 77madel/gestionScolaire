package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.CategorieDepense;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Une dépense de l'établissement (salaire, facture, fourniture, entretien...). */
public record DepenseDto(
        UUID id,
        @NotNull UUID anneeScolaireId,
        @NotNull CategorieDepense categorie,
        @NotBlank String libelle,
        @NotNull @Positive BigDecimal montant,
        @NotNull LocalDate dateDepense,
        String beneficiaire,
        /** Toujours renvoyé par le backend, jamais accepté du client (envoyé via /justificatif). */
        String nomFichierJustificatif
) {}
