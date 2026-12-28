package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/** UE reconnue par une décision. Son code la désigne dans toutes les versions de la maquette. */
@Entity
@Table(name = "univ_equivalence_ue")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EquivalenceUe {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "equivalence_id", nullable = false, updatable = false)
    private UUID equivalenceId;

    @Column(nullable = false, updatable = false, length = 20)
    private String code;

    @Column(nullable = false, updatable = false, length = 150)
    private String intitule;

    @Column(nullable = false, updatable = false)
    private int semestre;

    @Column(nullable = false, updatable = false)
    private int credits;

    /** Absente : l'UE est acquise sans compter dans la moyenne du semestre. */
    @Column(updatable = false)
    private BigDecimal moyenne;
}
