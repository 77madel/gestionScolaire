package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Soutenance d'un mémoire : jury, salle, horaire, puis note et procès-verbal (EF-STG-07 et 08). */
@Entity
@Table(name = "univ_soutenance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Soutenance extends EntiteEtablissement {

    @Id
    @Column(name = "memoire_id", nullable = false, updatable = false)
    private UUID memoireId;

    @Column(name = "salle_id", nullable = false)
    private UUID salleId;

    @Column(nullable = false)
    private LocalDateTime debut;

    @Column(nullable = false)
    private LocalDateTime fin;

    /** Sur 20. */
    private BigDecimal note;

    @Column(length = 2000)
    private String observations;

    /** Numéro du procès-verbal. */
    @Column(length = 30)
    private String numero;

    @Column(name = "note_le")
    private LocalDateTime noteLe;

    @Column(name = "note_par_id")
    private UUID noteParId;

    /** Épreuve du cours où la note est reportée. */
    @Column(name = "evaluation_id")
    private UUID evaluationId;
}
