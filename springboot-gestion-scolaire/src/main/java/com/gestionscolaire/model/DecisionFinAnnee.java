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

    /** Moyenne des trimestres suivis par l'élève ; vide pour une classe d'examen, où la décision suit le DEF ou le BAC. */
    @Column(name = "moyenne_annuelle", precision = 5, scale = 2)
    private java.math.BigDecimal moyenneAnnuelle;

    /** Moyenne juste sous le seuil : c'est le conseil qui choisit entre passage et redoublement. */
    @Column(name = "a_examiner", nullable = false)
    private boolean aExaminer;

    /** Redoublement envisagé pour un élève qui a déjà redoublé deux fois. */
    @Column(name = "alerte_redoublements", nullable = false)
    private boolean alerteRedoublements;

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

    /** Ce que l'application a proposé ; le type peut changer, pas cette ligne. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private com.gestionscolaire.model.enums.PropositionFinAnnee proposition;

    /** Série validée, au lycée. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filiere_validee_id")
    private Filiere filiereValidee;

    /** Obligatoire pour une exclusion. */
    @Column(length = 255)
    private String motif;

    @Column(name = "famille_entendue_le")
    private LocalDate familleEntendueLe;

    /** L'élève non admis à l'examen demande à redoubler. */
    @Column(name = "demande_redoublement", nullable = false)
    private boolean demandeRedoublement;
}
