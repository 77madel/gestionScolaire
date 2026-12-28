package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Place d'un étudiant et numéro de sa copie. L'identifiant sert de référence au correcteur, à qui il ne dit rien de l'étudiant. */
@Entity
@Table(name = "univ_examen_place")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExamenPlace extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Column(name = "salle_id", nullable = false)
    private UUID salleId;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "copie", nullable = false, updatable = false, length = 6)
    private String copie;
}
