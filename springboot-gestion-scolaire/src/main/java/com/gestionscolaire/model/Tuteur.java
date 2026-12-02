package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Parent(s)/tuteur(s) légal(aux) rattaché(s) à un élève.
 */
@Entity
@Table(name = "tuteur")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tuteur extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    /** Père, Mère, Tuteur légal... */
    @Column(name = "lien_parente", nullable = false, length = 50)
    private String lienParente;

    @Column(nullable = false, length = 20)
    private String telephone;

    @Column(length = 150)
    private String email;

    @Column(length = 255)
    private String adresse;

    @Column(name = "tuteur_principal", nullable = false)
    @Builder.Default
    private Boolean tuteurPrincipal = Boolean.FALSE;

    /** Compte de connexion du tuteur (rôle PARENT), optionnel - sert au filtrage par propriété. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;
}
