package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutPaiement;
import com.gestionscolaire.model.enums.TypePaiement;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PaiementScolariteDto(
        UUID id,
        @NotNull UUID eleveId,
        @NotNull UUID anneeScolaireId,
        @NotNull TypePaiement type,
        @NotNull BigDecimal montant,
        @NotNull LocalDate datePaiement,
        StatutPaiement statut,
        String numeroRecu
) {}
