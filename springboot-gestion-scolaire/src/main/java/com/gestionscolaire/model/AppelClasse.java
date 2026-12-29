package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.time.*;
import java.util.UUID;

/** Preuve qu'un appel a été fait, même sans absent (ABS-01, ABS-10). */
@Entity
@Table(name = "appel_classe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppelClasse extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    /** Vide : appel de la demi-journée. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creneau_id")
    private CreneauEdt creneau;

    @Column(name = "date_appel", nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(name = "demi_journee", nullable = false, length = 10)
    private DemiJournee demiJournee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutAppelClasse statut;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fait_par_id")
    private Utilisateur faitPar;

    /** Heure sur l'appareil de l'enseignant. */
    @Column(name = "fait_le")
    private LocalDateTime faitLe;

    /** Arrivée sur le serveur, plus tard si l'appel a été fait sans réseau. */
    @Column(name = "recu_le")
    private LocalDateTime recuLe;

    private Integer effectif;

    /** Augmente à chaque correction : deux saisies faites en même temps se voient. */
    @Column(nullable = false)
    private int version;

    @Column(name = "rappel_le")
    private LocalDateTime rappelLe;

    @Column(name = "signale_le")
    private LocalDateTime signaleLe;
}
