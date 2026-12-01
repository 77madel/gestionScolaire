package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutCarte;

import java.time.LocalDate;
import java.util.UUID;

public record CarteEleveDto(
        UUID id,
        UUID eleveId,
        UUID anneeScolaireId,
        Integer numeroVersion,
        String qrCodeValeur,
        LocalDate dateEdition,
        LocalDate dateValidite,
        String fichierPdf,
        StatutCarte statut
) {}
