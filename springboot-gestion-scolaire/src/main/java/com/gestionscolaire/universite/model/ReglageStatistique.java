package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Heures et jours d'ouverture : ce que l'université appelle une salle occupée à 100 %. */
@Entity
@Table(name = "univ_reglage_statistique")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageStatistique {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    @Column(nullable = false)
    @Builder.Default
    private LocalTime ouverture = LocalTime.of(8, 0);

    @Column(nullable = false)
    @Builder.Default
    private LocalTime fermeture = LocalTime.of(18, 0);

    /** Durée d'un créneau, en minutes. */
    @Column(nullable = false)
    @Builder.Default
    private int creneau = 120;

    /** De 1 (lundi) à 7 (dimanche), séparés par des virgules. */
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String jours = "1,2,3,4,5,6";

    public List<Integer> listeJours() {
        return Arrays.stream(jours.split(",")).map(Integer::valueOf).sorted().toList();
    }
}
