package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Table d'association : coefficient et volume horaire d'une matière pour un niveau donné.
 */
@Entity
@Table(name = "matiere_niveau",
        // cf. migration V15__filieres.sql : la contrainte d'origine (matiere_id, niveau_id) a été
        // élargie pour permettre un coefficient/volume horaire différent par filière (CLS-04).
        uniqueConstraints = @UniqueConstraint(columnNames = {"matiere_id", "niveau_id", "filiere_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MatiereNiveau extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "niveau_id", nullable = false)
    private Niveau niveau;

    /** Filière concernée ; null = s'applique à toutes les classes du niveau, quelle que soit leur filière - cf. CLS-04. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filiere_id")
    private Filiere filiere;

    @Column(nullable = false, precision = 3, scale = 1)
    private BigDecimal coefficient;

    @Column(name = "volume_horaire_hebdo", nullable = false, precision = 4, scale = 1)
    private BigDecimal volumeHoraireHebdo;
}
