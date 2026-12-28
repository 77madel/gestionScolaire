package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Salle d'un examen. places : celles qu'on utilise. */
@Entity
@Table(name = "univ_examen_salle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExamenSalle extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "salle_id", nullable = false, updatable = false)
    private UUID salleId;

    @Column(name = "places", nullable = false)
    private int places;
}
