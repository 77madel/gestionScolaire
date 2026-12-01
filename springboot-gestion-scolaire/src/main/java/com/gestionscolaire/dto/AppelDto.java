package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Appel d'une classe pour un créneau et une date donnés - cf. ABS-01. Seuls les élèves
 * absents ou en retard sont transmis ; les autres sont implicitement présents. Envoyer à
 * nouveau un appel pour le même créneau/date remplace l'appel précédent (synchronisation).
 */
public record AppelDto(
        @NotNull UUID classeId,
        @NotNull UUID creneauId,
        @NotNull LocalDate date,
        @NotNull UUID saisiParId,
        @NotNull List<AppelEntreeDto> absents
) {}
