package com.gestionscolaire.model;

import java.time.LocalDateTime;
import com.gestionscolaire.model.enums.StatutPaiement;
import com.gestionscolaire.model.enums.TypePaiement;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Suivi simplifié des frais scolaires (payé/impayé), sans module comptable complet.
 */
@Entity
@Table(name = "paiement_scolarite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SQLDelete(sql = "UPDATE paiement_scolarite SET supprime = true, date_suppression = now() WHERE id = ?")
@SQLRestriction("supprime = false")
public class PaiementScolarite extends EntiteSupprimable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TypePaiement type;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    @Column(name = "date_paiement", nullable = false)
    private LocalDate datePaiement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutPaiement statut;

    @Column(name = "numero_recu", unique = true, length = 30)
    private String numeroRecu;

    /** Personne qui a encaissé ; vide pour les paiements d'avant cette règle. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "encaisse_par_id")
    private Utilisateur encaissePar;

    /** Un paiement ne s'efface pas : son annulation est demandée avec un motif, puis acceptée par une autre personne. */
    @Column(name = "annulation_motif", length = 300)
    private String annulationMotif;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "annulation_demandee_par_id")
    private Utilisateur annulationDemandeePar;

    @Column(name = "annulation_demandee_le")
    private LocalDateTime annulationDemandeeLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "annule_par_id")
    private Utilisateur annulePar;

    @Column(name = "annule_le")
    private LocalDateTime annuleLe;

    public boolean estAnnule() {
        return annuleLe != null;
    }
}
