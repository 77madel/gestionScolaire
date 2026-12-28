package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Case remplie d'une feuille de notes. */
@Entity
@Table(name = "univ_note")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NoteUniversitaire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private EtatNote etat;

    /** Sur le barème de l'épreuve ; absente si l'étudiant n'a pas composé. */
    private BigDecimal valeur;

    /** Augmente à chaque modification : une saisie restée hors connexion n'efface pas une note plus récente. */
    @Column(nullable = false)
    private int version;

    @Column(name = "saisie_le", nullable = false)
    private LocalDateTime saisieLe;

    @Column(name = "saisie_par_id")
    private UUID saisieParId;
}
