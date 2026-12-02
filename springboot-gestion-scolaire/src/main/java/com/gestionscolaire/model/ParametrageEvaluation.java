package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeEvaluation;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Barème et coefficient par défaut d'un type d'évaluation (devoir/composition/examen),
 * paramétrés par niveau et matière - cf. NOT-02. Pré-remplissent le formulaire de création
 * d'évaluation (NOT-01), sans contraindre l'enseignant qui peut toujours les ajuster.
 */
@Entity
@Table(name = "parametrage_evaluation",
        uniqueConstraints = @UniqueConstraint(columnNames = {"niveau_id", "matiere_id", "type_evaluation"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParametrageEvaluation extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "niveau_id", nullable = false)
    private Niveau niveau;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_evaluation", nullable = false, length = 20)
    private TypeEvaluation typeEvaluation;

    @Column(nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal bareme = new BigDecimal("20.00");

    @Column(nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal coefficient = BigDecimal.ONE;
}
