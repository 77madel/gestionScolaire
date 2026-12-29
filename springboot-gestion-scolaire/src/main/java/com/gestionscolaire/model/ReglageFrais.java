package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Rappels, caisse et réduction de fratrie, choisis par l'école. */
@Entity
@Table(name = "reglage_frais")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageFrais {

    /** Une seule ligne par école : elle porte son identifiant. */
    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    /** Fermé au départ : l'école décide quand l'application écrit aux familles. */
    @Column(name = "rappels_actifs", nullable = false)
    private boolean rappelsActifs;

    @Column(name = "rappel_avant_jours", nullable = false)
    @Builder.Default
    private int rappelAvantJours = 5;

    @Column(name = "rappel_apres_jours", nullable = false)
    @Builder.Default
    private int rappelApresJours = 7;

    /** Un message à la famille pour chaque paiement. */
    @Column(name = "confirmer_paiement", nullable = false)
    private boolean confirmerPaiement;

    /** Pas de nouvelles espèces tant qu'une caisse d'un jour passé n'est pas comptée. */
    @Column(name = "comptage_exige", nullable = false)
    @Builder.Default
    private boolean comptageExige = true;

    /** Des espèces peuvent être reçues sans réseau, avec une série de reçus par appareil. */
    @Column(name = "caisse_sans_internet", nullable = false)
    @Builder.Default
    private boolean caisseSansInternet = true;

    /** Réduction proposée sur la scolarité quand un frère ou une sœur est déjà inscrit ; 0 : aucune. */
    @Column(name = "fratrie_pourcentage", nullable = false)
    private int fratriePourcentage;
}
