package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.MotifAbsencePersonnel;
import com.gestionscolaire.model.enums.StatutAbsencePersonnel;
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

/** Absence ou permission d'un enseignant (PER-04). */
@Entity
@Table(name = "absence_personnel")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AbsencePersonnel extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private MotifAbsencePersonnel motif;

    private String detail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutAbsencePersonnel statut;

    private String reponse;

    @Column(name = "declaree_le", nullable = false)
    private LocalDateTime declareeLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decidee_par_id")
    private Utilisateur decideePar;
}
