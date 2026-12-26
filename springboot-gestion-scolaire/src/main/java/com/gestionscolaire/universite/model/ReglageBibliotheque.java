package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Règles de prêt de la bibliothèque, fixées par la direction (EF-BIB-03). */
@Entity
@Table(name = "univ_reglage_bibliotheque")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageBibliotheque {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    @Column(name = "quota_etudiant", nullable = false)
    @Builder.Default
    private int quotaEtudiant = 3;

    @Column(name = "duree_etudiant", nullable = false)
    @Builder.Default
    private int dureeEtudiant = 14;

    @Column(name = "prolongations_etudiant", nullable = false)
    @Builder.Default
    private int prolongationsEtudiant = 1;

    @Column(name = "quota_enseignant", nullable = false)
    @Builder.Default
    private int quotaEnseignant = 6;

    @Column(name = "duree_enseignant", nullable = false)
    @Builder.Default
    private int dureeEnseignant = 30;

    @Column(name = "prolongations_enseignant", nullable = false)
    @Builder.Default
    private int prolongationsEnseignant = 2;

    /** Réservations en cours par lecteur. */
    @Column(nullable = false)
    @Builder.Default
    private int reservations = 3;

    /** Jours laissés pour venir prendre un livre réservé. */
    @Column(name = "mise_de_cote_jours", nullable = false)
    @Builder.Default
    private int miseDeCoteJours = 3;

    /** Jours avant l'échéance où le lecteur est prévenu. */
    @Column(name = "rappel_avant_jours", nullable = false)
    @Builder.Default
    private int rappelAvantJours = 2;

    /** Jours entre deux relances après l'échéance. */
    @Column(name = "relance_jours", nullable = false)
    @Builder.Default
    private int relanceJours = 7;

    /** Un lecteur en retard n'emprunte plus rien. */
    @Column(name = "retard_bloque", nullable = false)
    @Builder.Default
    private boolean retardBloque = true;

    public int quota(ProfilLecteur profil) {
        return profil == ProfilLecteur.ETUDIANT ? quotaEtudiant : quotaEnseignant;
    }

    public int duree(ProfilLecteur profil) {
        return profil == ProfilLecteur.ETUDIANT ? dureeEtudiant : dureeEnseignant;
    }

    public int prolongations(ProfilLecteur profil) {
        return profil == ProfilLecteur.ETUDIANT ? prolongationsEtudiant : prolongationsEnseignant;
    }
}
