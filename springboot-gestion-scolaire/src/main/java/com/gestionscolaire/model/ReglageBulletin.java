package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/** Notes et bulletins : ce que l'école choisit, en plus des seuils et des poids gardés dans sa fiche. */
@Entity
@Table(name = "reglage_bulletin")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageBulletin {

    /** Une seule ligne par école : elle porte son identifiant. */
    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    /** « Absent non justifié » compte zéro ; sinon l'épreuve ne compte pas. */
    @Column(name = "zero_absence_non_justifiee", nullable = false)
    private boolean zeroAbsenceNonJustifiee;

    /** Écart, sur 20, avec la période précédente à partir duquel une moyenne est à relire. */
    @Column(name = "ecart_inhabituel", nullable = false)
    @Builder.Default
    private BigDecimal ecartInhabituel = BigDecimal.valueOf(5);

    /** Rappels aux enseignants 7, 3 et 1 jours avant la date limite. */
    @Column(name = "relances_enseignants", nullable = false)
    @Builder.Default
    private boolean relancesEnseignants = true;

    /** Sur 20 ; vide : pas de tableau d'honneur. */
    @Column(name = "seuil_tableau_honneur")
    private BigDecimal seuilTableauHonneur;

    @Column(name = "afficher_rang_matiere", nullable = false)
    @Builder.Default
    private boolean afficherRangMatiere = true;

    /** Le bulletin attend le paiement des échéances dues le jour de sa publication. Fermé au départ : l'école décide. */
    @Column(name = "retenue_impayes", nullable = false)
    private boolean retenueImpayes;

    /** Durée du lien envoyé par SMS. */
    @Column(name = "lien_jours", nullable = false)
    @Builder.Default
    private int lienJours = 30;
}
