package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Poids d'une heure dans le service et délai d'alerte des contrats, fixés par la direction. */
@Entity
@Table(name = "univ_reglage_vacation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageVacation {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** En %, pour comparer un cours magistral à une heure de service. */
    @Column(name = "poids_cm", nullable = false)
    @Builder.Default
    private int poidsCm = 100;

    @Column(name = "poids_td", nullable = false)
    @Builder.Default
    private int poidsTd = 100;

    @Column(name = "poids_tp", nullable = false)
    @Builder.Default
    private int poidsTp = 100;

    /** Jours avant la fin d'un contrat. */
    @Column(name = "alerte_jours", nullable = false)
    @Builder.Default
    private int alerteJours = 30;

    /** Minutes de service pour ces minutes d'enseignement. */
    public int service(TypeGroupe type, int minutes) {
        int poids = switch (type) {
            case CM -> poidsCm;
            case TD -> poidsTd;
            case TP -> poidsTp;
        };
        return Math.round(minutes * poids / 100f);
    }
}
