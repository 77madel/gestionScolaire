package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Heures où un enseignant peut, ou ne peut pas, venir (EDT-08). */
@Entity
@Table(name = "disponibilite_enseignant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DisponibiliteEnseignant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Embedded
    private PlageHoraire plage;

    @Column(nullable = false)
    private boolean disponible;
}
