package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Classe rattachée à un niveau et une année scolaire (ex. "6e A").
 */
@Entity
@Table(name = "classe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Classe extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "niveau_id", nullable = false)
    private Niveau niveau;

    /** Filière/série de la classe (ex. Scientifique, Littéraire) ; null pour les niveaux sans filière - cf. CLS-04. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filiere_id")
    private Filiere filiere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Column(nullable = false, length = 30)
    private String nom;

    @Column(name = "effectif_max", nullable = false)
    private Integer effectifMax;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "professeur_principal_id")
    private Enseignant professeurPrincipal;
}
