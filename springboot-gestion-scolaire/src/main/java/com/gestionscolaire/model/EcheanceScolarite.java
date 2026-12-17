package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Une échéance (date limite + montant attendu) d'une tranche de scolarité, pour un niveau donné
 * sur une année scolaire donnée - permet de juger un retard de paiement par échéance dépassée
 * plutôt que par un seuil global en %, qui pénalisait injustement en début d'année.
 *
 * classe == null : échéancier par défaut de tout le niveau. classe renseignée : échéancier propre
 * à cette classe précise, qui remplace entièrement celui du niveau (pas de fusion) - cf.
 * GrilleTarifaire pour la même logique appliquée aux montants.
 */
@Entity
@Table(name = "echeance_scolarite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EcheanceScolarite extends EntiteEtablissement {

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

    @Column(nullable = false, length = 100)
    private String libelle;

    @Column(name = "date_echeance", nullable = false)
    private LocalDate dateEcheance;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal montant;
}
