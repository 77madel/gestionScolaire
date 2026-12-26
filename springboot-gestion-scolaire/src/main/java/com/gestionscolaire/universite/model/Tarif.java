package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Frais d'un niveau pour un statut d'étudiant, en francs CFA ; une ligne qui a servi se remplace (EF-INS-03, EF-FIN-01). */
@Entity
@Table(name = "univ_tarif")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tarif extends EntiteEtablissement {

    /** Statut de tout étudiant à qui la scolarité n'en a pas donné d'autre. */
    public static final String NORMAL = "Normal";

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

    @Column(nullable = false, updatable = false, length = 60)
    @Builder.Default
    private String statut = NORMAL;

    @Column(name = "remplace_le")
    private LocalDateTime remplaceLe;
}
