package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Période d'évaluation (trimestre/semestre).
 */
@Entity
@Table(name = "periode")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Periode extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /** Ex. "Trimestre 1" */
    @Column(nullable = false, length = 30)
    private String libelle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "date_limite_saisie_notes", nullable = false)
    private LocalDate dateLimiteSaisieNotes;

    /** Période dont le bulletin sert de base à la décision de fin d'année (une seule par année scolaire). */
    @Column(name = "periode_finale", nullable = false)
    @Builder.Default
    private boolean periodeFinale = false;
}
