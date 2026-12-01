package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.JourSemaine;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.List;

/**
 * Paramètres de génération automatique de l'emploi du temps d'une classe - cf. EDT-01.
 * La pause déjeuner (heureFinMatin -> heureDebutApresMidi) est implicite : laisser
 * heureDebutApresMidi/heureFinApresMidi à null pour une journée continue sans après-midi.
 */
public record ParametresGenerationEdtDto(
        @NotEmpty List<JourSemaine> jours,
        @NotNull LocalTime heureDebutMatin,
        @NotNull LocalTime heureFinMatin,
        LocalTime heureDebutApresMidi,
        LocalTime heureFinApresMidi,
        @NotNull Integer dureeCreneauMinutes
) {}
