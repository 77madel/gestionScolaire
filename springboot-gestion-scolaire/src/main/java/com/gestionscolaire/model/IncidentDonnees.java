package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Fuite ou perte de données, et ce qui a été fait (DCP-09). */
@Entity
@Table(name = "incident_donnees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IncidentDonnees extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "detecte_le", nullable = false)
    private LocalDate detecteLe;

    @Column(nullable = false, length = 2000)
    private String description;

    /** Quelles données, et de qui. */
    @Column(length = 500)
    private String concernes;

    @Column(length = 2000)
    private String mesures;

    @Column(name = "autorite_le")
    private LocalDate autoriteLe;

    @Column(name = "familles_le")
    private LocalDate famillesLe;

    @Column(name = "clos_le")
    private LocalDate closLe;

    @Column(name = "enregistre_le", nullable = false)
    private LocalDateTime enregistreLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enregistre_par_id")
    private Utilisateur enregistrePar;
}
