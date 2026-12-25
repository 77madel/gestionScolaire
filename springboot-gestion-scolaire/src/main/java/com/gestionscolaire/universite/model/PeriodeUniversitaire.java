package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/** Période du calendrier commun, ou propre à une formation (EF-STR-03, EF-STR-04). */
@Entity
@Table(name = "univ_periode")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PeriodeUniversitaire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    /** Absente : calendrier commun à toutes les formations. */
    @Column(name = "formation_id", updatable = false)
    private UUID formationId;

    /** 1 : semestres impairs (S1, S3...) ; 2 : semestres pairs. */
    @Column(nullable = false)
    private int semestre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypePeriode type;

    @Column(nullable = false)
    private LocalDate debut;

    @Column(nullable = false)
    private LocalDate fin;
}
