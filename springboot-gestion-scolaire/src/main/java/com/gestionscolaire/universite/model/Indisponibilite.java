package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/** Moments où un enseignant ne peut pas donner cours (EF-EDT-04). */
@Entity
@Table(name = "univ_indisponibilite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Indisponibilite extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Column(nullable = false)
    private LocalDate debut;

    @Column(nullable = false)
    private LocalDate fin;

    /** 1 = lundi ... 7 = dimanche ; null : tous les jours de la période. */
    private Integer jour;

    /** Null : toute la journée. */
    @Column(name = "heure_debut")
    private LocalTime heureDebut;

    @Column(name = "heure_fin")
    private LocalTime heureFin;

    @Column(length = 200)
    private String motif;

    /** Vrai si ce créneau, dans une même journée, tombe sur l'indisponibilité. */
    public boolean touche(LocalDateTime debutSeance, LocalDateTime finSeance) {
        LocalDate date = debutSeance.toLocalDate();
        return !date.isBefore(debut) && !date.isAfter(fin)
                && (jour == null || jour == date.getDayOfWeek().getValue())
                && (heureDebut == null || debutSeance.toLocalTime().isBefore(heureFin) && finSeance.toLocalTime().isAfter(heureDebut));
    }
}
