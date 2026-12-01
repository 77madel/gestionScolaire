package com.gestionscolaire.dto;

import java.util.List;

/**
 * Tableau de bord de direction : indicateurs clés de l'année scolaire active - cf. STA-01
 * (effectifs par classe/niveau, taux d'absentéisme, taux de réussite).
 */
public record TableauBordDto(
        long effectifTotal,
        List<EffectifClasseDto> effectifsParClasse,
        List<EffectifNiveauDto> effectifsParNiveau,
        /** % d'absences/retards non justifiés rapporté au volume de cours pondéré par les effectifs - cf. STA-01. */
        double tauxAbsenteisme,
        /** % de décisions de fin d'année validées en PASSAGE parmi (PASSAGE + REDOUBLEMENT) - les sorties
         * d'élève (SORTIE) sont exclues du calcul, n'étant pas un échec scolaire - cf. STA-01. */
        double tauxReussite,
        long totalAbsencesNonJustifiees,
        long totalDecisionsValidees
) {}
