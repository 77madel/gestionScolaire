package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Semestre acquis avant DoniSo ou dans une autre université. */
@Entity
@Table(name = "univ_semestre_reconnu")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SemestreReconnu extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(name = "semestre", nullable = false, updatable = false)
    private int semestre;

    /** Sans elle, la mention ne se calcule pas. */
    @Column(name = "moyenne")
    private BigDecimal moyenne;

    /** Relevé, procès-verbal ou décision qui le prouve. */
    @Column(name = "reference", nullable = false, length = 200)
    private String reference;

    @Column(name = "reconnu_le", nullable = false)
    private LocalDateTime reconnuLe;

    @Column(name = "reconnu_par_id")
    private UUID reconnuParId;
}
