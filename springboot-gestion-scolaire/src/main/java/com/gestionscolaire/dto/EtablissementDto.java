package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record EtablissementDto(
        UUID id,
        String nom,
        String logo,
        String adresse,
        String telephone,
        String email,
        String cachet,
        UUID anneeScolaireActiveId,
        String carteCouleurPrimaire,
        String carteCouleurSecondaire,
        String carteTitre,
        String cartePiedDePage,
        boolean carteAfficherPhoto,
        boolean carteAfficherQrCode,
        BigDecimal seuilPassage,
        Integer bulletinDecimalesMoyenne,
        boolean bulletinAfficherRang,
        boolean bulletinAfficherAssiduite,
        BigDecimal bulletinSeuilFelicitations,
        BigDecimal bulletinSeuilEncouragements,
        BigDecimal bulletinSeuilAvertissement,
        BigDecimal bulletinCoefDevoir,
        BigDecimal bulletinCoefExamen,
        BigDecimal bulletinCoefConduite,
        BigDecimal bulletinConduiteNoteBase,
        BigDecimal bulletinConduitePenalite,
        String bulletinMaquettePdf,
        String bulletinMaquettePositions,
        Integer seuilAlerteAbsencesNonJustifiees,
        Integer seuilAlerteRetardsNonJustifies,
        String lettreAvertissementModele
) {}
