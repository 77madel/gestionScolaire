package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Justificatif d'absence ; accepté, il couvre toutes les séances de l'étudiant entre ses deux dates (EF-PRE-05). */
@Entity
@Table(name = "univ_justificatif")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Justificatif extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(nullable = false, updatable = false)
    private LocalDate debut;

    @Column(nullable = false, updatable = false)
    private LocalDate fin;

    @Column(nullable = false, updatable = false, length = 500)
    private String motif;

    /** Null pour un papier gardé par la scolarité. */
    @Column(updatable = false, length = 255)
    private String fichier;

    @Column(name = "nom_fichier", updatable = false, length = 255)
    private String nomFichier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutJustificatif statut;

    @Column(name = "depose_le", nullable = false, updatable = false)
    private LocalDateTime deposeLe;

    @Column(name = "depose_par_id", updatable = false)
    private UUID deposeParId;

    @Column(name = "decision_motif", length = 500)
    private String decisionMotif;

    @Column(name = "decide_le")
    private LocalDateTime decideLe;

    @Column(name = "decide_par_id")
    private UUID decideParId;

    public boolean couvre(LocalDate jour) {
        return !jour.isBefore(debut) && !jour.isAfter(fin);
    }
}
