package com.gestionscolaire.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;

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
        // Boolean (pas boolean) : un établissement créé via creer-avec-admin n'envoie que le nom,
        // il faut pouvoir distinguer "absent du payload" (-> true par défaut, cf. EtablissementController.toEntity)
        // de "explicitement décoché" (false) - avec un boolean primitif les deux cas sont indiscernables
        // et un payload partiel désactivait silencieusement ces options dès la création.
        Boolean carteAfficherPhoto,
        Boolean carteAfficherQrCode,
        @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal seuilPassage,
        @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal seuilExamenConseil,
        @PositiveOrZero @Max(4) Integer bulletinDecimalesMoyenne,
        Boolean bulletinAfficherRang,
        Boolean bulletinAfficherAssiduite,
        @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal bulletinSeuilFelicitations,
        @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal bulletinSeuilEncouragements,
        @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal bulletinSeuilAvertissement,
        @PositiveOrZero BigDecimal bulletinCoefDevoir,
        @PositiveOrZero BigDecimal bulletinCoefExamen,
        @PositiveOrZero @DecimalMax("99.9") BigDecimal bulletinCoefClasseCycle1,
        @PositiveOrZero @DecimalMax("99.9") BigDecimal bulletinCoefCompositionCycle1,
        @PositiveOrZero BigDecimal bulletinCoefConduite,
        @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal bulletinConduiteNoteBase,
        @PositiveOrZero BigDecimal bulletinConduitePenalite,
        String bulletinMaquettePdf,
        String bulletinMaquettePositions,
        Integer seuilAlerteAbsencesNonJustifiees,
        Integer seuilAlerteRetardsNonJustifies,
        @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(240) Integer delaiInactiviteMinutes,
        String lettreAvertissementModele,
        String vitrineSlogan,
        String vitrineHoraires,
        String vitrineFacebook,
        String vitrineLinkedin,
        String vitrineX,
        String vitrineInstagram,
        String vitrineWhatsapp,
        boolean vitrineActive,
        String vitrineHeroTitre,
        String vitrineHeroAccroche,
        String vitrineAPropos,
        String vitrineCouleurPrimaire,
        String vitrineCouleurAccent,
        String vitrineImageHero,
        String vitrineImageAPropos1,
        String vitrineImageAPropos2,
        String vitrineImageCta
) {}
