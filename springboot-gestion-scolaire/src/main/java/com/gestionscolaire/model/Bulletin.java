package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutBulletin;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Bulletin scolaire d'un élève pour une période donnée.
 * Un bulletin déjà publié n'est jamais modifié directement : toute correction
 * crée une nouvelle ligne avec un numéro de version incrémenté (cf. règles de gestion).
 */
@Entity
@Table(name = "bulletin")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SQLDelete(sql = "UPDATE bulletin SET supprime = true, date_suppression = now() WHERE id = ?")
@SQLRestriction("supprime = false")
public class Bulletin extends EntiteSupprimable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "periode_id", nullable = false)
    private Periode periode;

    @Column(name = "moyenne_generale", precision = 5, scale = 2)
    private BigDecimal moyenneGenerale;

    private Integer rang;

    @Column(name = "taux_assiduite", precision = 5, scale = 2)
    private BigDecimal tauxAssiduite;

    /** Calculée automatiquement : note de base établissement moins pénalités (absences non justifiées, incidents). */
    @Column(name = "note_conduite", precision = 4, scale = 2)
    private BigDecimal noteConduite;

    @Column(name = "appreciation_generale", columnDefinition = "TEXT")
    private String appreciationGenerale;

    /** Ex. Félicitations, Encouragements. */
    @Column(name = "decision_conseil", length = 255)
    private String decisionConseil;

    /**
     * Vraie décision du conseil de classe (passage/redoublement/sortie), reprise de
     * DecisionFinAnnee sur la période finale uniquement si elle est déjà validée - cf. NOT-07.
     * Distincte de decisionConseil, qui n'est qu'une mention auto-calculée.
     */
    @Column(name = "decision_conseil_finale", length = 255)
    private String decisionConseilFinale;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutBulletin statut;

    @Column(nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "date_generation", nullable = false)
    private LocalDateTime dateGeneration;

    @Column(name = "total_points", precision = 10, scale = 4)
    private BigDecimal totalPoints;

    @Column(name = "total_coefficients", precision = 5, scale = 1)
    private BigDecimal totalCoefficients;

    @Column(name = "moyenne_classe", precision = 5, scale = 2)
    private BigDecimal moyenneClasse;

    @Column(name = "moyenne_max", precision = 5, scale = 2)
    private BigDecimal moyenneMax;

    @Column(name = "moyenne_min", precision = 5, scale = 2)
    private BigDecimal moyenneMin;

    /** Moyenne des périodes suivies, sur le bulletin de la dernière. */
    @Column(name = "moyenne_annuelle", precision = 5, scale = 2)
    private BigDecimal moyenneAnnuelle;

    @Column(name = "ex_aequo", nullable = false)
    private boolean exAequo;

    /** Nombre d'élèves classés. */
    @Column(name = "effectif_classe")
    private Integer effectifClasse;

    @Column(name = "heures_absence", precision = 6, scale = 1)
    private BigDecimal heuresAbsence;

    @Column(name = "nombre_retards")
    private Integer nombreRetards;

    /** La mention vient du conseil de classe : un nouveau calcul ne la change pas. */
    @Column(name = "mention_choisie", nullable = false)
    private boolean mentionChoisie;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publie_par_id")
    private Utilisateur publiePar;

    @Column(name = "publie_le")
    private LocalDateTime publieLe;

    /** Pourquoi la direction l'a publié avec des matières sans note (règle 12). */
    @Column(name = "motif_incomplet", length = 255)
    private String motifIncomplet;

    /** Ce qui est imprimé, figé à la publication. Vide pour un brouillon et pour les anciens bulletins. */
    @Column(columnDefinition = "TEXT")
    private String contenu;

    /** Tirages après publication : le premier est l'original, les suivants des duplicatas. */
    @Column(nullable = false)
    private int impressions;

    @Column(name = "code_verification", length = 40)
    private String codeVerification;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat_remise", nullable = false, length = 12)
    @Builder.Default
    private com.gestionscolaire.model.enums.EtatRemise etatRemise = com.gestionscolaire.model.enums.EtatRemise.NON_PUBLIE;

    /** Somme due à la publication et pas encore payée. */
    @Column(name = "montant_du", precision = 12, scale = 0)
    private BigDecimal montantDu;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exception_par_id")
    private Utilisateur exceptionPar;

    @Column(name = "exception_motif", length = 255)
    private String exceptionMotif;

    @Column(name = "libere_le")
    private LocalDateTime libereLe;

    /** Une famille peut l'avoir. */
    public boolean estRemis() {
        return statut == StatutBulletin.PUBLIE && etatRemise == com.gestionscolaire.model.enums.EtatRemise.LIBERE;
    }
}
