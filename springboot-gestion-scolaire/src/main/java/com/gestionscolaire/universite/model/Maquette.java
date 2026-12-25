package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Version du contenu et des règles d'évaluation d'une formation, propre à une promotion (EF-MAQ-06). */
@Entity
@Table(name = "univ_maquette")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Maquette extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(nullable = false, updatable = false)
    private int version;

    /** Promotion concernée, ex. "2026-2027". */
    @Column(nullable = false, length = 40)
    private String promotion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutMaquette statut;

    @Embedded
    @Builder.Default
    private ReglesEvaluation regles = new ReglesEvaluation();

    @Column(name = "soumise_par_id")
    private UUID soumiseParId;

    @Column(name = "soumise_le")
    private LocalDateTime soumiseLe;

    @Column(name = "validee_par_id")
    private UUID valideeParId;

    @Column(name = "validee_le")
    private LocalDateTime valideeLe;

    /** Raison du dernier renvoi en brouillon par la direction. */
    @Column(name = "motif_retour", length = 500)
    private String motifRetour;
}
