package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Travail remis par un étudiant ; un nouveau dépôt remplace l'ancien. */
@Entity
@Table(name = "univ_devoir_depot")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepotDevoir extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "devoir_id", nullable = false, updatable = false)
    private UUID devoirId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    /** Numéro de l'accusé de dépôt. */
    @Column(nullable = false, length = 30)
    private String numero;

    @Column(nullable = false)
    private String fichier;

    @Column(name = "nom_fichier", nullable = false)
    private String nomFichier;

    @Column(nullable = false)
    private int poids;

    /** SHA-256 du fichier gardé. */
    @Column(nullable = false, length = 64)
    private String empreinte;

    @Column(length = 500)
    private String commentaire;

    @Column(name = "depose_le", nullable = false)
    private LocalDateTime deposeLe;

    @Column(name = "en_retard", nullable = false)
    private boolean enRetard;

    /** Appréciation de l'enseignant. */
    @Column(length = 2000)
    private String retour;

    @Column(name = "retour_le")
    private LocalDateTime retourLe;
}
