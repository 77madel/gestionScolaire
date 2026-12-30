package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.JourSemaine;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.LocalTime;

/** De telle heure à telle heure, un jour de la semaine. */
@Embeddable
public record PlageHoraire(
        @Enumerated(EnumType.STRING) @Column(name = "jour", nullable = false, length = 10) JourSemaine jour,
        @Column(name = "debut", nullable = false) LocalTime debut,
        @Column(name = "fin", nullable = false) LocalTime fin) {

    public boolean chevauche(PlageHoraire autre) {
        return jour == autre.jour && debut.isBefore(autre.fin) && fin.isAfter(autre.debut);
    }

    public boolean contient(PlageHoraire autre) {
        return jour == autre.jour && !debut.isAfter(autre.debut) && !fin.isBefore(autre.fin);
    }
}
