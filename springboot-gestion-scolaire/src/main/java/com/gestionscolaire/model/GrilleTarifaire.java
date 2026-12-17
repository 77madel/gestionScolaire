package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Montants attendus (frais d'inscription + scolarité annuelle) pour un niveau donné, sur une
 * année scolaire donnée - référence permettant de calculer ce qu'un élève doit encore payer,
 * tous types de paiement confondus (cf. PaiementScolariteService.situation).
 *
 * classe == null : s'applique à tout le niveau (cas par défaut). classe renseignée : surcharge
 * valable uniquement pour cette classe précise (ex. section bilingue, option payante) - cf.
 * signalement "les montants ne sont pas forcément les mêmes selon les classes".
 */
@Entity
@Table(name = "grille_tarifaire")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GrilleTarifaire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "niveau_id", nullable = false)
    private Niveau niveau;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "classe_id")
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Column(name = "montant_frais_inscription", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal montantFraisInscription = BigDecimal.ZERO;

    @Column(name = "montant_scolarite_annuelle", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal montantScolariteAnnuelle = BigDecimal.ZERO;
}
