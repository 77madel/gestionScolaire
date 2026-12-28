package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Décision du jury pour un étudiant (EF-JUR-06). */
@Entity
@Table(name = "univ_jury_decision")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JuryDecision extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "jury_id", nullable = false, updatable = false)
    private UUID juryId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    /** Ce que donnaient les calculs au moment de décider. */
    @Enumerated(EnumType.STRING)
    @Column(name = "proposee", nullable = false, length = 12)
    private DecisionJury proposee;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 12)
    private DecisionJury decision;

    /** Obligatoire quand le jury s'écarte de la proposition. */
    @Column(name = "motif", length = 500)
    private String motif;

    @Column(name = "decidee_par_id")
    private UUID decideeParId;

    @Column(name = "decidee_le", nullable = false)
    private LocalDateTime decideeLe;
}
