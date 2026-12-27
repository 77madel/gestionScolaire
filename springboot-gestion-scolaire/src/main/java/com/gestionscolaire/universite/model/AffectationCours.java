package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Enseignant chargé d'un EC auprès d'un groupe (PR-15). Le groupe porte l'année et le semestre. */
@Entity
@Table(name = "univ_affectation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AffectationCours extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Column(name = "ec_id", nullable = false, updatable = false)
    private UUID ecId;

    @Column(name = "groupe_id", nullable = false, updatable = false)
    private UUID groupeId;

    /** Motif, quand la charge maximale de l'enseignant est dépassée. */
    @Column(length = 500, updatable = false)
    private String derogation;
}
