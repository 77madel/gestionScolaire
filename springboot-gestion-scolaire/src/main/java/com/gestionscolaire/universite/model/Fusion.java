package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Deux dossiers signalés comme la même personne, puis réunis ou non (EF-DOS-09). */
@Entity
@Table(name = "univ_fusion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Fusion extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    /** Dossier qui reste. */
    @Column(name = "garde_id", nullable = false, updatable = false)
    private UUID gardeId;

    /** Dossier masqué par la fusion. */
    @Column(name = "double_id", nullable = false, updatable = false)
    private UUID doubleId;

    @Column(name = "garde_matricule", nullable = false, updatable = false, length = 20)
    private String gardeMatricule;

    @Column(name = "double_matricule", nullable = false, updatable = false, length = 20)
    private String doubleMatricule;

    @Column(name = "double_nom", nullable = false, updatable = false, length = 201)
    private String doubleNom;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutFusion statut;

    @Column(nullable = false, updatable = false, length = 500)
    private String motif;

    @Column(name = "proposee_le", nullable = false, updatable = false)
    private LocalDateTime proposeeLe;

    @Column(name = "proposee_par_id", updatable = false)
    private UUID proposeeParId;

    @Column(name = "decidee_le")
    private LocalDateTime decideeLe;

    @Column(name = "decidee_par_id")
    private UUID decideeParId;

    @Column(name = "decision_motif", length = 500)
    private String decisionMotif;

    /** Ce que la fusion a déplacé, en JSON (cf. ReunionDossiers) : son annulation remet exactement cela. */
    @Column(columnDefinition = "TEXT")
    private String deplacements;
}
