package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Règles de calcul (RG-EVA-01 à 09) : celles de l'université, puis celles de chaque maquette. Les valeurs de départ sont celles du cahier des charges. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class ReglesEvaluation {

    @Column(name = "credits_par_semestre", nullable = false)
    @Builder.Default
    private int creditsParSemestre = 30;

    /** En % ; un EC peut avoir sa propre part de contrôle continu. */
    @Column(name = "poids_controle_continu", nullable = false)
    @Builder.Default
    private int poidsControleContinu = 40;

    @Column(name = "poids_examen", nullable = false)
    @Builder.Default
    private int poidsExamen = 60;

    @Column(name = "seuil_validation", nullable = false)
    @Builder.Default
    private BigDecimal seuilValidation = BigDecimal.TEN;

    /** Un EC sous cette note empêche de valider son UE. Absente : aucune note éliminatoire. */
    @Column(name = "note_eliminatoire")
    private BigDecimal noteEliminatoire;

    /** Les EC d'une UE se compensent ; sinon, chaque EC doit atteindre le seuil. */
    @Column(name = "compensation_dans_ue", nullable = false)
    @Builder.Default
    private boolean compensationDansUe = true;

    @Column(name = "compensation_entre_ue", nullable = false)
    private boolean compensationEntreUe;

    /** Une UE sous cette moyenne n'est jamais compensée par les autres. Absente : pas de minimum. */
    @Column(name = "moyenne_ue_minimum")
    private BigDecimal moyenneUeMinimum;

    @Enumerated(EnumType.STRING)
    @Column(name = "absence_justifiee", nullable = false, length = 12)
    @Builder.Default
    private AbsenceJustifiee absenceJustifiee = AbsenceJustifiee.A_REMPLACER;

    /** Au rattrapage, les EC réussis d'une UE non validée sont gardés. */
    @Column(name = "ec_conserves", nullable = false)
    @Builder.Default
    private boolean ecConserves = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "rattrapage_remplace", nullable = false, length = 12)
    @Builder.Default
    private RattrapageRemplace rattrapageRemplace = RattrapageRemplace.EXAMEN;

    @Enumerated(EnumType.STRING)
    @Column(name = "note_retenue", nullable = false, length = 12)
    @Builder.Default
    private NoteRetenue noteRetenue = NoteRetenue.MEILLEURE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private Arrondi arrondi = Arrondi.CENTIEME;

    /** Crédits qui peuvent manquer à un étudiant admis à passer quand même (RG-EVA-10). 0 : aucun passage avec dette. */
    @Column(name = "credits_dette_max", nullable = false)
    private int creditsDetteMax;

    /** Un prérequis non acquis bloque l'inscription ; sinon, il est seulement signalé (EF-MAQ-05). */
    @Column(name = "prerequis_bloquants", nullable = false)
    private boolean prerequisBloquants;
}
