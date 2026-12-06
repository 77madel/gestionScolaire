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

    @Column(name = "fichier_pdf", length = 255)
    private String fichierPdf;
}
