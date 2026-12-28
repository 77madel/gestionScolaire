package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Bourse, exonération, remise ou prise en charge ; elle ne compte qu'une fois validée (EF-FIN-08). */
@Entity
@Table(name = "univ_remise")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Remise extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TypeRemise type;

    /** Part des frais, null pour un montant fixe. */
    @Column(updatable = false)
    private Integer pourcentage;

    /** Calculé sur les frais, puis figé à la validation. */
    @Column(nullable = false)
    private long montant;

    /** Qui accorde la bourse ou paie à la place de l'étudiant. */
    @Column(updatable = false, length = 150)
    private String organisme;

    @Column(nullable = false, updatable = false, length = 500)
    private String motif;

    /** Décision jointe. */
    @Column(nullable = false, updatable = false, length = 255)
    private String fichier;

    @Column(name = "nom_fichier", nullable = false, updatable = false, length = 255)
    private String nomFichier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutRemise statut;

    @Column(name = "saisie_le", nullable = false, updatable = false)
    private LocalDateTime saisieLe;

    @Column(name = "saisie_par_id", updatable = false)
    private UUID saisieParId;

    @Column(name = "decidee_le")
    private LocalDateTime decideeLe;

    @Column(name = "decidee_par_id")
    private UUID decideeParId;

    @Column(name = "decision_motif", length = 500)
    private String decisionMotif;
}
