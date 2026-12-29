package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutPaiement;
import com.gestionscolaire.model.enums.TypePaiement;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PaiementScolariteDto(
        UUID id,
        @NotNull UUID eleveId,
        @NotNull UUID anneeScolaireId,
        @NotNull TypePaiement type,
        @NotNull @Positive BigDecimal montant,
        @NotNull @PastOrPresent LocalDate datePaiement,
        StatutPaiement statut,
        String numeroRecu,
        String encaissePar,
        String annulationMotif,
        java.time.LocalDateTime annulationDemandeeLe,
        java.time.LocalDateTime annuleLe
) {}
