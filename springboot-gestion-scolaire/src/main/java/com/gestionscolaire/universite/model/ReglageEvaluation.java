package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/** Règles d'évaluation de l'université, fixées par la direction ; chaque nouvelle maquette les reprend. */
@Entity
@Table(name = "univ_reglage_evaluation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageEvaluation {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    @Embedded
    @Builder.Default
    private ReglesEvaluation regles = new ReglesEvaluation();

    /** Jours laissés après une épreuve pour saisir ses notes ; ensuite, l'EC est signalé en retard (EF-EVA-11). */
    @Column(name = "delai_saisie_jours", nullable = false)
    @Builder.Default
    private int delaiSaisieJours = 15;

    /** La scolarité, le responsable et la direction peuvent saisir à la place de l'enseignant. */
    @Column(name = "saisie_par_personnel", nullable = false)
    private boolean saisieParPersonnel;

    /** Points sur 20 : au-delà, l'écart entre deux correcteurs est signalé (EF-EVA-10). */
    @Column(name = "ecart_correcteurs", nullable = false)
    @Builder.Default
    private BigDecimal ecartCorrecteurs = BigDecimal.valueOf(3);
}
