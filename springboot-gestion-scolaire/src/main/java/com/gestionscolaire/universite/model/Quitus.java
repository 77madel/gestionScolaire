package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Accord d'un service avant l'édition d'un diplôme (EF-DIP-06). */
@Entity
@Table(name = "univ_quitus")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Quitus extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(name = "service", nullable = false, updatable = false, length = 80)
    private String service;

    @Column(name = "donne_le", nullable = false, updatable = false)
    private LocalDateTime donneLe;

    @Column(name = "enregistre_par_id", updatable = false)
    private UUID enregistreParId;
}
