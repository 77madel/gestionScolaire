package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Vue agrégée tous établissements confondus, réservée au SUPER_ADMIN (cf. SecurityConfig) -
 * uniquement des totaux, jamais de détail par établissement ou par élève.
 */
public record StatistiquesPlateformeDto(
        long nombreEtablissements,
        long nombreEtablissementsActifs,
        List<ComptageRoleDto> comptesParRole,
        long nombreEleves,
        long nombrePaiements,
        BigDecimal montantTotalPaiements,
        long connexionsEchoueesDernieres24h,
        List<JournalAuditDto> dernieresActions
) {}
