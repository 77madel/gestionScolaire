package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Note sur 20 d'un étudiant à un ECUE, pour une année universitaire et une session. */
@Entity
@Table(name = "lmd_note")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NoteLmd extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ecue_id", nullable = false)
    private Ecue ecue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private SessionExamen session;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal valeur;

    @Column(name = "date_saisie", nullable = false)
    private LocalDate dateSaisie;
}
