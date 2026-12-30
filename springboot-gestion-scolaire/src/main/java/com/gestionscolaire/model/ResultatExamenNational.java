package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.model.enums.ResultatExamen;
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
import java.util.UUID;

/** Résultat d'un élève au DEF ou au BAC pour une année scolaire (un seul par élève, année et examen). */
@Entity
@Table(name = "resultat_examen")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResultatExamenNational extends EntiteEtablissement {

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
    @Column(nullable = false, length = 10)
    private ExamenNational examen;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ResultatExamen resultat;

    @Column(length = 30)
    private String mention;

    @Column(name = "date_saisie", nullable = false)
    private LocalDate dateSaisie;
}
