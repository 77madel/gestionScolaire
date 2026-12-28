package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.TypeDecision;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Décision de fin d'année : passage, redoublement ou sortie, soumise à validation
 * explicite de l'administration (cf. règles de gestion du cahier des charges).
 */
@Entity
@Table(name = "decision_fin_annee")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DecisionFinAnnee extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_decision", nullable = false, length = 20)
    private TypeDecision typeDecision;

    /** Motif d'une sortie proposée : DIPLOME (admis au BAC), ORIENTE_LYCEE (admis au DEF sans lycée sur place). */
    @Enumerated(EnumType.STRING)
    @Column(name = "motif_sortie", length = 20)
    private com.gestionscolaire.model.enums.MotifSortie motifSortie;

    /** Niveau suggéré automatiquement par le système à partir du bulletin final. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "niveau_propose_id")
    private Niveau niveauPropose;

    /** Niveau validé par l'administration (peut différer de la proposition). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "niveau_valide_id")
    private Niveau niveauValide;

    @Column(name = "date_proposition")
    private LocalDate dateProposition;

    @Column(name = "date_validation")
    private LocalDate dateValidation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "valide_par_utilisateur_id")
    private Utilisateur validePar;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutDecision statut;
}
