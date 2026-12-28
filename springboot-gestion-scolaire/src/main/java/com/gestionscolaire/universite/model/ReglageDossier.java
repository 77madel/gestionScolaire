package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Règles du dossier de l'étudiant, propres à chaque université. */
@Entity
@Table(name = "univ_reglage_dossier")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageDossier {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Un changement de nom, de naissance ou de sexe demande une pièce du dossier (EF-DOS-02). */
    @Column(name = "piece_identite", nullable = false)
    @Builder.Default
    private boolean pieceIdentite = true;

    /** Jours avant la fin de validité d'une pièce où l'étudiant est prévenu. */
    @Column(name = "alerte_jours", nullable = false)
    @Builder.Default
    private int alerteJours = 30;

    /** Années entre la dernière activité de l'étudiant et l'archivage de son dossier. */
    @Column(name = "conservation_annees", nullable = false)
    @Builder.Default
    private int conservationAnnees = 10;

    /** Personne ou service qui répond des données personnelles ; affiché sur la page publique. */
    @Column(name = "responsable_donnees", length = 150)
    private String responsableDonnees;

    @Column(name = "contact_donnees", length = 150)
    private String contactDonnees;

    /** Numéro du récépissé ou de l'autorisation de l'APDP. */
    @Column(name = "recepisse_apdp", length = 80)
    private String recepisseApdp;

    /** Texte propre à l'université, ajouté à la fin de la page. */
    @Column(name = "complement_donnees", length = 2000)
    private String complementDonnees;
}
