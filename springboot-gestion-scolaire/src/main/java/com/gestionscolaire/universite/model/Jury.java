package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Jury d'un semestre et d'une session (EF-JUR-01). */
@Entity
@Table(name = "univ_jury")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Jury extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(name = "semestre", nullable = false, updatable = false)
    private int semestre;

    @Column(name = "session", nullable = false, updatable = false)
    private int session;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 10)
    @Builder.Default
    private StatutJury statut = StatutJury.PREPARE;

    @Column(name = "president_id", nullable = false)
    private UUID presidentId;

    @Column(name = "ouvert_le")
    private LocalDateTime ouvertLe;

    /** Décision qui a rouvert la délibération ; le prochain PV la cite. */
    @Column(name = "motif_reouverture", length = 500)
    private String motifReouverture;
}
