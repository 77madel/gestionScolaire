package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Rappel envoyé à un étudiant pour des frais en retard (EF-FIN-11). */
@Entity
@Table(name = "univ_relance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Relance extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(nullable = false, updatable = false)
    private long montant;

    @Column(nullable = false, updatable = false, length = 3000)
    private String message;

    @Column(name = "par_email", nullable = false, updatable = false)
    private boolean parEmail;

    @Column(name = "par_application", nullable = false, updatable = false)
    private boolean parApplication;

    @Column(name = "envoyee_le", nullable = false, updatable = false)
    private LocalDateTime envoyeeLe;

    /** Null pour une relance automatique. */
    @Column(name = "envoyee_par_id", updatable = false)
    private UUID envoyeeParId;
}
