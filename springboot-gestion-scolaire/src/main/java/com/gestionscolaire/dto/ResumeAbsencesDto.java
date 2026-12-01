package com.gestionscolaire.dto;

import java.util.Map;

/** Réponse de GET /api/espace-eleve/absences/resume : total/justifiées/non-justifiées + détail par matière. */
public record ResumeAbsencesDto(
        long total,
        long justifiees,
        long nonJustifiees,
        Map<String, Long> totalParMatiere
) {}
