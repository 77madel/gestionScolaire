package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Détail par matière d'un bulletin (moyenne, coefficient, appréciation).
 */
@Entity
@Table(name = "bulletin_matiere")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulletinMatiere extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bulletin_id", nullable = false)
    private Bulletin bulletin;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    /** Gardée avec 6 décimales pour que la moyenne générale tombe juste ; affichée avec 2. */
    @Column(name = "moyenne_matiere", precision = 9, scale = 6)
    private BigDecimal moyenneMatiere;

    @Column(name = "note_classe", precision = 9, scale = 6)
    private BigDecimal noteClasse;

    @Column(name = "note_composition", precision = 9, scale = 6)
    private BigDecimal noteComposition;

    /** Moyenne x coefficient. */
    @Column(name = "total_points", precision = 10, scale = 4)
    private BigDecimal totalPoints;

    private Integer rang;

    @Column(length = 200)
    private String enseignant;

    @Column(precision = 3, scale = 1)
    private BigDecimal coefficient;

    @Column(name = "appreciation_matiere", length = 255)
    private String appreciationMatiere;

    /** Détail des notes individuelles (ex. "Devoir : 15, Composition : 17"), en plus de la moyenne - cf. NOT-07. */
    @Column(name = "notes_detail", columnDefinition = "TEXT")
    private String notesDetail;
}
