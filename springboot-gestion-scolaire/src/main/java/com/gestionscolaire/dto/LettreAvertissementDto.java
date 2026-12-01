package com.gestionscolaire.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record LettreAvertissementDto(
        UUID id,
        UUID eleveId,
        UUID classeId,
        LocalDate dateDebut,
        LocalDate dateFin,
        long absencesNonJustifiees,
        long retardsNonJustifies,
        String contenu,
        UUID saisiParId,
        LocalDateTime dateGeneration
) {}
