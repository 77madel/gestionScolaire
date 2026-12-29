package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeEvaluation;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Devoir/composition/examen donné à une classe dans une matière.
 */
@Entity
@Table(name = "evaluation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Evaluation extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "periode_id", nullable = false)
    private Periode periode;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_evaluation", nullable = false, length = 20)
    private TypeEvaluation typeEvaluation;

    /** Ex. « Devoir n° 2 ». */
    @Column(length = 100)
    private String libelle;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal bareme = new BigDecimal("20.00");

    /**
     * Poids de cette évaluation dans le calcul de la moyenne de matière.
     * Sans ce champ, un devoir comptait autant qu'une composition ou un examen -
     * corrigé ici (cf. migration V4__coefficient_evaluation.sql).
     */
    @Column(nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal coefficient = BigDecimal.ONE;

    /**
     * Dérogation exceptionnelle de date limite de saisie, accordée par la direction pour cette
     * évaluation précise (null = pas de dérogation, la date limite de la période s'applique) - cf. NOT-05.
     */
    @Column(name = "date_limite_derogation")
    private LocalDate dateLimiteDerogation;
}
