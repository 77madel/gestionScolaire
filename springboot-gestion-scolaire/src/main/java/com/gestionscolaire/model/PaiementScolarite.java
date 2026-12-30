package com.gestionscolaire.model;

import java.time.LocalDateTime;
import com.gestionscolaire.model.enums.StatutPaiement;
import com.gestionscolaire.model.enums.ModePaiement;
import com.gestionscolaire.model.enums.Remboursement;
import com.gestionscolaire.model.enums.TypePaiement;
import java.util.EnumMap;
import java.util.Map;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Encaissement et reçu : il ne se modifie pas et ne s'efface pas (FRA-04, FRA-05).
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

    /** Vide si le reçu règle plusieurs frais. */
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private TypePaiement type;

    /** Part de chaque frais ; leur somme fait le montant. */
    @ElementCollection
    @CollectionTable(name = "paiement_imputation", joinColumns = @JoinColumn(name = "paiement_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "type", length = 30)
    @Column(name = "montant", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private Map<TypePaiement, BigDecimal> imputations = new EnumMap<>(TypePaiement.class);

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    @Column(name = "date_paiement", nullable = false)
    private LocalDate datePaiement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutPaiement statut;

    @Column(name = "numero_recu", unique = true, length = 30)
    private String numeroRecu;

    /** Vide pour les paiements d'avant cette information. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ModePaiement mode;

    /** Numéro du chèque, du virement ou de la transaction. */
    @Column(length = 100)
    private String reference;

    @Column(name = "enregistre_le", updatable = false)
    private LocalDateTime enregistreLe;

    /** Lu dans le QR code du reçu. */
    @Column(name = "code_verification", length = 40)
    private String codeVerification;

    /** Reçu donné avant la validation de l'inscription (règle 26). */
    @Column(name = "inscription_en_attente", nullable = false, updatable = false)
    private boolean inscriptionEnAttente;

    /** Reçus déjà remis : les suivants portent la mention « duplicata ». */
    @Column(nullable = false)
    private int impressions;

    /** Caisse où sont entrées les espèces. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "caisse_id")
    private CaisseJournee caisse;

    /** Versement d'un organisme et non de la famille. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prise_en_charge_id")
    private RemiseScolarite priseEnCharge;

    /** Inscription refusée : ce que la direction a décidé. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Remboursement remboursement;

    @Enumerated(EnumType.STRING)
    @Column(name = "remboursement_mode", length = 20)
    private ModePaiement remboursementMode;

    @Column(name = "remboursement_motif", length = 300)
    private String remboursementMotif;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "remboursement_par_id")
    private Utilisateur remboursementPar;

    @Column(name = "remboursement_le")
    private LocalDateTime remboursementLe;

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

    public boolean estRendu() {
        return remboursement == Remboursement.RENDU;
    }

    /** L'argent est toujours à l'école. */
    public boolean compte() {
        return !estAnnule() && !estRendu();
    }
}
