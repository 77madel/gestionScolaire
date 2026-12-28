package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Enseignant qui surveille une salle. */
@Entity
@Table(name = "univ_examen_surveillant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExamenSurveillant extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "salle_id", nullable = false, updatable = false)
    private UUID salleId;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;
}
