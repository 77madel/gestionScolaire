package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Contrôle des notes d'un EC pour une session (EF-EVA-08). */
@Entity
@Table(name = "univ_controle_notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ControleNotes extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    /** En majuscules, comme dans EvaluationUniversitaire. */
    @Column(name = "ec_code", nullable = false, updatable = false, length = 20)
    private String ecCode;

    /** 1 : contrôle continu et examen ; 2 : rattrapage. */
    @Column(nullable = false, updatable = false)
    private int session;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private StatutControle statut = StatutControle.SAISIE;

    @Column(name = "transmis_par_id")
    private UUID transmisParId;

    @Column(name = "transmis_le")
    private LocalDateTime transmisLe;

    @Column(name = "verrouille_par_id")
    private UUID verrouilleParId;

    @Column(name = "verrouille_le")
    private LocalDateTime verrouilleLe;

    /** Raison du dernier renvoi à l'enseignant. */
    @Column(name = "motif_renvoi", length = 500)
    private String motifRenvoi;
}
