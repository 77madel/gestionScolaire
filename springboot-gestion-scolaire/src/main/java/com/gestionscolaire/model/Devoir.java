package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Devoir déposé par un enseignant pour une matière/classe/année, avec des consignes et un
 * fichier de consignes optionnel. Chaque élève de la classe peut y soumettre une DevoirSoumission.
 */
@Entity
@Table(name = "devoir")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Devoir extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String titre;

    @Column(columnDefinition = "TEXT")
    private String consignes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Column(name = "date_creation", nullable = false)
    @Builder.Default
    private LocalDateTime dateCreation = LocalDateTime.now();

    @Column(name = "date_limite")
    private LocalDateTime dateLimite;

    @Column(name = "fichier_consigne", length = 500)
    private String fichierConsigne;

    @Column(name = "nom_fichier_consigne", length = 255)
    private String nomFichierConsigne;
}
