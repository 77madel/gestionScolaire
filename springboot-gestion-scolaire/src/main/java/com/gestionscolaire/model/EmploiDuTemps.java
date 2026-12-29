package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutEmploiDuTemps;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Une version de l'emploi du temps de toute l'école, en projet ou publiée (EDT-01, EDT-05). */
@Entity
@Table(name = "emploi_du_temps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmploiDuTemps extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Column(nullable = false)
    private int version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutEmploiDuTemps statut;

    @Column(name = "date_effet")
    private LocalDate dateEffet;

    /** Dernier jour où cette version s'applique ; vide pour la dernière publiée. */
    @Column(name = "fin_effet")
    private LocalDate finEffet;

    @Column(name = "cree_le", nullable = false)
    private LocalDateTime creeLe;

    @Column(name = "publie_le")
    private LocalDateTime publieLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publie_par_id")
    private Utilisateur publiePar;
}
