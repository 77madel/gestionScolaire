package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Note obtenue par un élève à une évaluation donnée.
 */
@Entity
@Table(name = "note",
        uniqueConstraints = @UniqueConstraint(columnNames = {"evaluation_id", "eleve_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SQLDelete(sql = "UPDATE note SET supprime = true, date_suppression = now() WHERE id = ?")
@SQLRestriction("supprime = false")
public class Note extends EntiteSupprimable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_id", nullable = false)
    private Evaluation evaluation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private com.gestionscolaire.model.enums.StatutNote statut = com.gestionscolaire.model.enums.StatutNote.NOTE;

    /** Présente seulement si l'élève a été noté. */
    @Column(precision = 5, scale = 2)
    private BigDecimal valeur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "saisi_par_utilisateur_id", nullable = false)
    private Utilisateur saisiPar;

    @Column(name = "date_saisie", nullable = false)
    private LocalDateTime dateSaisie;
}
