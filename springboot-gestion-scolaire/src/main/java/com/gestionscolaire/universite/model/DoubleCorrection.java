package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Épreuve corrigée deux fois : l'enseignant choisi note les copies à son tour (EF-EVA-10). */
@Entity
@Table(name = "univ_double_correction")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoubleCorrection extends EntiteEtablissement {

    @Id
    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "correcteur_id", nullable = false)
    private UUID correcteurId;
}
