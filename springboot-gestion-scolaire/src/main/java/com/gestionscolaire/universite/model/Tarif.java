package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Frais d'inscription d'un niveau, en francs CFA (EF-INS-03). */
@Entity
@Table(name = "univ_tarif")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tarif extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(nullable = false, updatable = false)
    private int niveau;

    @Column(nullable = false)
    private long montant;

    /** À verser avant la validation (EF-INS-04). */
    @Column(nullable = false)
    private long minimum;
}
