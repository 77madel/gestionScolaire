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

/** Entrée du catalogue : livre, revue, mémoire ou ressource numérique (EF-BIB-01). */
@Entity
@Table(name = "univ_ouvrage")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ouvrage extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private GenreOuvrage genre;

    @Column(nullable = false, length = 300)
    private String titre;

    @Column(nullable = false, length = 300)
    private String auteurs;

    @Column(length = 500)
    private String sujets;

    @Column(nullable = false, length = 50)
    private String cote;

    @Column(length = 150)
    private String editeur;

    private Integer annee;

    @Column(length = 13)
    private String isbn;

    @Column(length = 3000)
    private String resume;

    /** Se consulte à la bibliothèque, ne s'emprunte pas. */
    @Column(name = "sur_place", nullable = false)
    private boolean surPlace;

    @Column(length = 500)
    private String lien;

    @Column(length = 255)
    private String fichier;

    @Column(name = "nom_fichier", length = 255)
    private String nomFichier;

    /** Mémoire soutenu dans DoniSo : son fichier et l'accord de l'auteur restent avec lui. */
    @Column(name = "memoire_id", updatable = false)
    private UUID memoireId;

    /** Vide pour un mémoire soutenu dans DoniSo. */
    @Enumerated(EnumType.STRING)
    @Column(length = 15)
    private Diffusion diffusion;

    @Column(nullable = false)
    private boolean archive;

    /** Texte de la recherche, sans accents ni majuscules. */
    @Column(nullable = false, length = 1500)
    private String recherche;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;
}
