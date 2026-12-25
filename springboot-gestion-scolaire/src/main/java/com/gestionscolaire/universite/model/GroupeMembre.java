package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Étudiant inscrit affecté à un groupe. */
@Entity
@Table(name = "univ_groupe_membre")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GroupeMembre extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "groupe_id", nullable = false, updatable = false)
    private UUID groupeId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    /** Motif, si l'effectif maximal était déjà atteint. */
    @Column(updatable = false, length = 500)
    private String derogation;
}
