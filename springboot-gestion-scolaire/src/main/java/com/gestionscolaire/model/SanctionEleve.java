package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeSanction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Suite donnée à un incident ; sans decideeLe, elle n'est que proposée (VIE-01). */
@Entity
@Table(name = "sanction_eleve")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SanctionEleve extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private IncidentDiscipline incident;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeSanction type;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    private String detail;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proposee_par_id")
    private Utilisateur proposeePar;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decidee_par_id")
    private Utilisateur decideePar;

    @Column(name = "decidee_le")
    private LocalDateTime decideeLe;

    @Column(name = "famille_informee_le")
    private LocalDateTime familleInformeeLe;
}
