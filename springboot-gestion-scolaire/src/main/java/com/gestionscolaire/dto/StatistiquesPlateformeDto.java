package com.gestionscolaire.dto;

import java.util.List;

/**
 * Vue agrégée tous établissements confondus, réservée au SUPER_ADMIN (cf. SecurityConfig) -
 * uniquement des totaux, jamais de détail par établissement ou par élève,
 * ni l'argent des établissements.
 */
public record StatistiquesPlateformeDto(
        long nombreEtablissements,
        long nombreEtablissementsActifs,
        List<ComptageRoleDto> comptesParRole,
        long nombreEleves,
        long connexionsEchoueesDernieres24h,
        List<JournalAuditDto> dernieresActions
) {}
