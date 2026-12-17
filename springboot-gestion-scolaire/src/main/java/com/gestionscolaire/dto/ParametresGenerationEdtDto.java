package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.JourSemaine;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalTime;
import java.util.List;

/**
 * Paramètres de génération automatique de l'emploi du temps d'une classe - cf. EDT-01.
 * La pause déjeuner (heureFinMatin -> heureDebutApresMidi) est implicite : laisser
 * heureDebutApresMidi/heureFinApresMidi à null pour une journée continue sans après-midi.
 * dureeCreneauMinutes doit être strictement positif : CreneauEdtServiceImpl.ajouterTranches()
 * boucle en ajoutant cette durée à l'heure courante jusqu'à dépasser l'heure de fin - une durée
 * nulle ou négative ferait boucler indéfiniment (l'heure courante n'avance jamais).
 */
public record ParametresGenerationEdtDto(
        @NotEmpty List<JourSemaine> jours,
        @NotNull LocalTime heureDebutMatin,
        @NotNull LocalTime heureFinMatin,
        LocalTime heureDebutApresMidi,
        LocalTime heureFinApresMidi,
        @NotNull @Positive Integer dureeCreneauMinutes
) {}
