package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Résultat et décision d'un étudiant dans un PV signé. */
@Entity
@Table(name = "univ_pv_ligne")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LigneProcesVerbal extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "pv_id", nullable = false, updatable = false)
    private UUID pvId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, updatable = false, length = 12)
    private DecisionJury decision;

    /** Moyennes, points et décision, en JSON. */
    @Column(name = "detail", nullable = false, updatable = false)
    private String detail;
}
