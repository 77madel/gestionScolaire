package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutFait;
import com.gestionscolaire.model.enums.TypeFait;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Incident ou félicitation (VIE-01). Un incident traité baisse la note de conduite de sa période, comme une absence non justifiée. */
@Entity
@Table(name = "incident_discipline")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentDiscipline extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    /** Vide si le fait tombe hors des périodes de l'année. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "periode_id")
    private Periode periode;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false, length = 255)
    private String motif;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "saisi_par_utilisateur_id", nullable = false)
    private Utilisateur saisiPar;

    @Column(name = "date_saisie", nullable = false)
    private LocalDateTime dateSaisie;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private TypeFait type = TypeFait.INCIDENT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private StatutFait statut = StatutFait.A_EXAMINER;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "traite_par_id")
    private Utilisateur traitePar;

    @Column(name = "traite_le")
    private LocalDateTime traiteLe;

    @Column(name = "famille_informee_le")
    private LocalDateTime familleInformeeLe;
}
