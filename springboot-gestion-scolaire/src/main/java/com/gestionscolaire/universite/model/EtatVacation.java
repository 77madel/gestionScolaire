package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Heures approuvées d'un enseignant, et le montant à lui payer (EF-ENS-07). */
@Entity
@Table(name = "univ_etat_vacation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EtatVacation extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Column(nullable = false, updatable = false, length = 30)
    private String numero;

    @Column(name = "jusqu_au", nullable = false, updatable = false)
    private LocalDate jusquAu;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private StatutEtatVacation statut = StatutEtatVacation.A_PAYER;

    @Column(nullable = false, updatable = false)
    private long brut;

    @Column(name = "taux_retenue", nullable = false, updatable = false)
    private BigDecimal tauxRetenue;

    @Column(nullable = false, updatable = false)
    private long retenue;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @Column(name = "cree_par_id", updatable = false)
    private UUID creeParId;

    @Column(name = "paye_le")
    private LocalDate payeLe;

    @Column(name = "paye_par_id")
    private UUID payeParId;

    @Enumerated(EnumType.STRING)
    @Column(length = 15)
    private ModeVersement mode;

    @Column(length = 100)
    private String reference;

    /** Raison de l'annulation. */
    @Column(length = 500)
    private String motif;

    public long net() {
        return brut - retenue;
    }
}
