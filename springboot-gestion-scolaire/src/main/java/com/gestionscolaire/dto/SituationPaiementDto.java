package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Situation de paiement consolidée d'un élève pour une année scolaire : relie les différents
 * types de paiement (frais d'inscription, tranches de scolarité) à un montant dû de référence
 * (cf. GrilleTarifaire) et à un échéancier (cf. EcheanceScolarite) pour juger un éventuel retard
 * par échéance dépassée non couverte, plutôt que par un seuil global en %.
 */
public record SituationPaiementDto(
        UUID eleveId,
        UUID anneeScolaireId,
        BigDecimal montantDuInscription,
        BigDecimal montantPayeInscription,
        BigDecimal montantDuScolarite,
        BigDecimal montantPayeScolarite,
        BigDecimal montantDuTotal,
        BigDecimal montantPayeTotal,
        BigDecimal resteAPayer,
        int pourcentagePaye,
        /** Ce qui aurait dû être payé à ce jour (frais d'inscription + échéances déjà passées). */
        BigDecimal montantAttenduADate,
        boolean enRetard,
        /** Aucun tarif configuré pour le niveau/année de cet élève - montants dus à 0 par défaut. */
        boolean grilleTarifaireAbsente,
        List<EcheanceSituationDto> echeances
) {
    public record EcheanceSituationDto(
            UUID id,
            String libelle,
            LocalDate dateEcheance,
            BigDecimal montant,
            boolean depassee,
            /** Le cumul des paiements de scolarité couvre-t-il cette échéance et toutes celles qui la précèdent ? */
            boolean couverte
    ) {}
}
