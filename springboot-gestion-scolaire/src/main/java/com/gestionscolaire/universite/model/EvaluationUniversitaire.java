package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Épreuve d'un EC pour une année (EF-EVA-01), commune à tous ses groupes. */
@Entity
@Table(name = "univ_evaluation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvaluationUniversitaire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "ec_id", nullable = false, updatable = false)
    private UUID ecId;

    /** En majuscules. Il reste le même d'une version de maquette à l'autre, et relie l'épreuve aux étudiants de toutes. */
    @Column(name = "ec_code", nullable = false, updatable = false, length = 20)
    private String ecCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private TypeEvaluation type;

    @Column(nullable = false, length = 100)
    private String intitule;

    @Column(name = "date_epreuve", nullable = false)
    private LocalDate date;

    /** En % du contrôle continu, ou de l'examen. Absent pour un remplacement et un rattrapage. */
    private Integer poids;

    @Column(nullable = false)
    private BigDecimal bareme;

    /** Épreuve remplacée, pour les étudiants qui en étaient absents avec une raison. */
    @Column(name = "remplace_id", updatable = false)
    private UUID remplaceId;
}
