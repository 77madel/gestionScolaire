package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Stage d'un étudiant et sa convention, suivie jusqu'à la signature des trois parties (EF-STG-01). */
@Entity
@Table(name = "univ_stage")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Stage extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, updatable = false, length = 30)
    private String numero;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(name = "entreprise_id", nullable = false)
    private UUID entrepriseId;

    @Column(name = "encadreur_id")
    private UUID encadreurId;

    @Column(nullable = false, length = 300)
    private String sujet;

    @Column(nullable = false)
    private LocalDate debut;

    @Column(nullable = false)
    private LocalDate fin;

    /** Personne qui suit le stagiaire dans l'entreprise. */
    @Column(nullable = false, length = 150)
    private String maitre;

    @Column(name = "maitre_telephone", length = 30)
    private String maitreTelephone;

    @Column(name = "signe_etudiant")
    private LocalDate signeEtudiant;

    @Column(name = "signe_entreprise")
    private LocalDate signeEntreprise;

    @Column(name = "signe_universite")
    private LocalDate signeUniversite;

    /** Convention signée, numérisée. */
    @Column(length = 255)
    private String fichier;

    @Column(name = "nom_fichier", length = 255)
    private String nomFichier;

    @Column(name = "annule_le")
    private LocalDateTime annuleLe;

    @Column(name = "motif_annulation", length = 500)
    private String motifAnnulation;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @Column(name = "cree_par_id", updatable = false)
    private UUID creeParId;

    public boolean estSignee() {
        return signeEtudiant != null && signeEntreprise != null && signeUniversite != null;
    }

    public boolean aUneSignature() {
        return signeEtudiant != null || signeEntreprise != null || signeUniversite != null;
    }
}
