package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypePaiement;
import com.gestionscolaire.model.enums.TypeRemise;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Compte d'un élève pour une année. Les totaux sont ceux de la famille ; ce que doit un organisme est dans prisesEnCharge.
 * exigible : ce qui est arrivé à échéance et reste impayé.
 */
public record SituationPaiementDto(
        UUID eleveId, UUID anneeScolaireId, UUID inscriptionId, StatutDossier statutInscription, String classe,
        List<PosteDto> postes, BigDecimal montantDuTotal, BigDecimal montantPayeTotal, BigDecimal resteAPayer, int pourcentagePaye,
        BigDecimal exigible, boolean enRetard, int joursRetard,
        /** Aucun tarif pour cette classe : ce que doit l'élève est inconnu. */
        boolean grilleTarifaireAbsente,
        /** Les tranches ont été convenues avec la famille. */
        boolean echeancierConvenu, boolean rappelsSuspendus,
        List<EcheanceSituationDto> echeances, List<PriseEnChargeDto> prisesEnCharge
) {
    /** brut : le tarif ; reductions : remises et parts des organismes ; du : ce qui reste à la charge de la famille. */
    public record PosteDto(TypePaiement type, BigDecimal brut, BigDecimal reductions, BigDecimal du, BigDecimal paye, BigDecimal reste) {
    }

    public record EcheanceSituationDto(TypePaiement type, String libelle, LocalDate dateEcheance, BigDecimal montant, BigDecimal reste, boolean depassee, boolean couverte) {
    }

    public record PriseEnChargeDto(UUID id, TypeRemise type, String organisme, TypePaiement frais, BigDecimal montant, BigDecimal paye, BigDecimal reste) {
    }
}
