package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/** Part des frais à régler avant une date, pour toute l'année académique. */
@Entity
@Table(name = "univ_tranche")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tranche extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(nullable = false, updatable = false)
    private LocalDate echeance;

    /** En % du montant dû. */
    @Column(nullable = false, updatable = false)
    private int part;
}
