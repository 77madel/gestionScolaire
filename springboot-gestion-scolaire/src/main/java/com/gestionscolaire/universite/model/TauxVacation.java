package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Prix d'une heure à partir d'une date (EF-ENS-07). */
@Entity
@Table(name = "univ_taux_vacation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TauxVacation extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    /** Absent : tous les grades. */
    @Column(updatable = false, length = 100)
    private String grade;

    /** Absent : cours, TD et TP. */
    @Enumerated(EnumType.STRING)
    @Column(updatable = false, length = 2)
    private TypeGroupe type;

    @Column(nullable = false, updatable = false)
    private int montant;

    @Column(nullable = false, updatable = false)
    private LocalDate depuis;
}
