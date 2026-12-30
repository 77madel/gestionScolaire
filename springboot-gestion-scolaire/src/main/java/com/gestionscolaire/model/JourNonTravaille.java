package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.time.*;
import java.util.UUID;

/** Jours fériés, congés et fermetures : ni appel, ni message d'absence (cahier, § 2.2). */
@Entity
@Table(name = "jour_non_travaille")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourNonTravaille extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Column(nullable = false)
    private LocalDate debut;

    @Column(nullable = false)
    private LocalDate fin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeJourNonTravaille type;

    @Column(nullable = false, length = 100)
    private String libelle;
}
