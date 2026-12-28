package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Sortie ou suspension d'un étudiant, puis son retour éventuel (EF-DOS-05, EF-DOS-06). */
@Entity
@Table(name = "univ_depart")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Depart extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private TypeDepart type;

    /** Null pour une suspension. */
    @Enumerated(EnumType.STRING)
    @Column(updatable = false, length = 10)
    private MotifDepart motif;

    @Column(name = "date_effet", nullable = false, updatable = false)
    private LocalDate dateEffet;

    /** Fin prévue d'une suspension : elle ne vaut pas retour, qui se décide. */
    @Column(name = "retour_prevu", updatable = false)
    private LocalDate retourPrevu;

    @Column(nullable = false, updatable = false, length = 500)
    private String decision;

    @Column(name = "saisi_par_id", updatable = false)
    private UUID saisiParId;

    @Column(name = "saisi_le", nullable = false, updatable = false)
    private LocalDateTime saisiLe;

    @Column(name = "compte_ferme", nullable = false)
    private boolean compteFerme;

    /** Null tant que l'étudiant n'est pas réintégré. */
    @Column(name = "date_retour")
    private LocalDate dateRetour;

    @Column(name = "retour_decision", length = 500)
    private String retourDecision;

    @Column(name = "retour_par_id")
    private UUID retourParId;
}
