package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutRecuSansInternet;
import com.gestionscolaire.model.enums.TypePaiement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Reçu donné sans réseau. Il ne disparaît jamais : il devient un paiement, ou il est annulé, et son numéro reste. */
@Entity
@Table(name = "recu_sans_internet")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecuSansInternet extends EntiteEtablissement {

    /** Tiré au hasard par l'appareil. */
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poste_id", nullable = false, updatable = false)
    private PosteCaisse poste;

    @Column(nullable = false, updatable = false)
    private int numero;

    /** Vide tant que l'inscription faite sans réseau n'est pas arrivée. */
    @Column(name = "eleve_id")
    private UUID eleveId;

    @Column(name = "inscription_attendue", updatable = false)
    private UUID inscriptionAttendue;

    @Column(name = "eleve_nom", nullable = false, updatable = false, length = 210)
    private String eleveNom;

    @Column(name = "annee_scolaire_id", nullable = false, updatable = false)
    private UUID anneeScolaireId;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private TypePaiement type;

    /** Somme écrite sur le reçu remis à la famille. */
    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    @Column(name = "saisi_le", nullable = false, updatable = false)
    private LocalDateTime saisiLe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "saisi_par_id", nullable = false, updatable = false)
    private Utilisateur saisiPar;

    @Column(name = "recu_le", nullable = false, updatable = false)
    private LocalDateTime recuLe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutRecuSansInternet statut;

    /** Pourquoi il est à vérifier, ou ce qui a été décidé. */
    @Column(length = 400)
    private String motif;

    @Column(name = "paiement_id")
    private UUID paiementId;

    @Column(name = "tranche_par_id")
    private UUID trancheParId;

    @Column(name = "tranche_le")
    private LocalDateTime trancheLe;

    public String numeroRecu() {
        return "RECU-" + saisiLe.getYear() + "-" + poste.getSerie() + "-" + String.format("%04d", numero);
    }
}
