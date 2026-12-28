package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Points de jury ajoutés à la moyenne d'une UE (EF-JUR-05). */
@Entity
@Table(name = "univ_jury_point")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JuryPoint extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "jury_id", nullable = false, updatable = false)
    private UUID juryId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(name = "ue_id", nullable = false, updatable = false)
    private UUID ueId;

    @Column(name = "points", nullable = false)
    private BigDecimal points;

    @Column(name = "motif", nullable = false, length = 500)
    private String motif;

    @Column(name = "accorde_par_id")
    private UUID accordeParId;

    @Column(name = "accorde_le", nullable = false)
    private LocalDateTime accordeLe;
}
