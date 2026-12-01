package com.gestionscolaire.service;

import com.gestionscolaire.model.Periode;

import java.util.List;
import java.util.UUID;

public interface PeriodeService {
    Periode create(Periode periode);
    Periode update(UUID id, Periode periode);
    Periode findById(UUID id);
    List<Periode> findByAnneeScolaire(UUID anneeScolaireId);

    /** Vérifie si la date limite de saisie des notes est dépassée pour cette période - cf. NOT-05. */
    boolean saisieEncoreOuverte(UUID periodeId);

    /** Marque cette période comme "finale" (démarque automatiquement l'ancienne, une seule à la fois). */
    Periode marquerFinale(UUID id);

    void deleteById(UUID id);
}
