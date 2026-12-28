package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/** Séance datée de l'emploi du temps (EF-EDT-01). Ses groupes sont dans SeanceGroupe. */
@Entity
@Table(name = "univ_seance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Seance extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    /** Commun aux séances répétées chaque semaine ; une séance déplacée seule quitte sa série. */
    @Column(name = "serie_id")
    private UUID serieId;

    @Column(name = "ec_id", nullable = false)
    private UUID ecId;

    @Column(name = "enseignant_id", nullable = false)
    private UUID enseignantId;

    @Column(name = "salle_id", nullable = false)
    private UUID salleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 2)
    private TypeGroupe type;

    @Column(nullable = false)
    private LocalDateTime debut;

    @Column(nullable = false)
    private LocalDateTime fin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    @Setter(AccessLevel.NONE)
    private StatutSeance statut = StatutSeance.PLANIFIEE;

    /** Suit le statut ; la base refuse deux séances qui occupent le même enseignant, la même salle ou le même groupe. */
    @Column(nullable = false)
    @Builder.Default
    @Setter(AccessLevel.NONE)
    private boolean occupe = true;

    /** Visible par les étudiants et l'enseignant. */
    @Column(nullable = false)
    private boolean publiee;

    /** Motif du remplacement, quand l'enseignant n'est pas affecté à l'EC. */
    @Column(length = 500)
    private String remplacement;

    /** Raison du report ou de l'annulation. */
    @Column(length = 500)
    private String motif;

    /** Séance reportée ou annulée que celle-ci rattrape. */
    @Column(name = "origine_id", updatable = false)
    private UUID origineId;

    public void setStatut(StatutSeance statut) {
        this.statut = statut;
        this.occupe = statut.occupe();
    }

    public int minutes() {
        return (int) Duration.between(debut, fin).toMinutes();
    }
}
