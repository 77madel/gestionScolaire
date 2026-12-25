package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Correction d'une note verrouillée, demandée puis décidée par une autre personne (EF-EVA-09). */
@Entity
@Table(name = "univ_correction_note")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CorrectionNote extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    /** Absent : la case était vide. */
    @Enumerated(EnumType.STRING)
    @Column(name = "ancien_etat", updatable = false, length = 16)
    private EtatNote ancienEtat;

    @Column(name = "ancienne_valeur", updatable = false)
    private BigDecimal ancienneValeur;

    @Enumerated(EnumType.STRING)
    @Column(name = "nouvel_etat", nullable = false, updatable = false, length = 16)
    private EtatNote nouvelEtat;

    @Column(name = "nouvelle_valeur", updatable = false)
    private BigDecimal nouvelleValeur;

    @Column(nullable = false, updatable = false, length = 500)
    private String motif;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutCorrection statut;

    @Column(name = "demandee_par_id", updatable = false)
    private UUID demandeeParId;

    @Column(name = "demandee_le", nullable = false, updatable = false)
    private LocalDateTime demandeeLe;

    @Column(name = "decidee_par_id")
    private UUID decideeParId;

    @Column(name = "decidee_le")
    private LocalDateTime decideeLe;

    @Column(name = "decision_motif", length = 500)
    private String decisionMotif;
}
