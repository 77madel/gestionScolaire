package com.gestionscolaire.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "reglage_pilotage")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglagePilotage {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** 1 : lundi, 7 : dimanche, 0 : jamais. */
    @Column(name = "jour_synthese", nullable = false)
    @Builder.Default
    private int jourSynthese = 1;

    @Column(name = "derniere_synthese")
    private LocalDate derniereSynthese;
}
