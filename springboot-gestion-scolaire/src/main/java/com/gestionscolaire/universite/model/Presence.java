package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Présence d'un étudiant à une séance (EF-PRE-02). */
@Entity
@Table(name = "univ_presence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Presence extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "seance_id", nullable = false, updatable = false)
    private UUID seanceId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutPresence statut;

    @Column(name = "minutes_retard")
    private Integer minutesRetard;

    /** Moment où cette valeur a été donnée ou changée. */
    @Column(name = "saisie_le", nullable = false)
    private LocalDateTime saisieLe;
}
