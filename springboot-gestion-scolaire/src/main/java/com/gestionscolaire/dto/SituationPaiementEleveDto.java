package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Ligne allégée de la situation de paiement d'un élève - utilisée pour la vue d'ensemble d'une
 * classe entière (cf. PaiementScolariteService.situationParClasse), sans le détail de l'échéancier.
 */
public record SituationPaiementEleveDto(
        UUID eleveId,
        String eleveNom,
        String elevePrenom,
        String eleveMatricule,
        String classeNom,
        BigDecimal montantDuTotal,
        BigDecimal montantPayeTotal,
        BigDecimal resteAPayer,
        boolean enRetard
) {}
