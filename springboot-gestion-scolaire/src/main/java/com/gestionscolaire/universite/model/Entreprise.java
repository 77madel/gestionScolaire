package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Entreprise ou organisme qui accueille des stagiaires (EF-STG-01). */
@Entity
@Table(name = "univ_entreprise")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Entreprise extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String nom;

    @Column(length = 100)
    private String secteur;

    @Column(nullable = false, length = 255)
    private String adresse;

    /** Personne qui signe pour l'entreprise. */
    @Column(nullable = false, length = 150)
    private String representant;

    @Column(length = 30)
    private String telephone;

    @Column(length = 150)
    private String email;

    @Column(nullable = false)
    private boolean archivee;
}
