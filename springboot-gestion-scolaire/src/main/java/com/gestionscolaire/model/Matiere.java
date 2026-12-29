package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Matière enseignée.
 */
@Entity
@Table(name = "matiere")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Matiere extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String libelle;

    @Column(unique = true, length = 10)
    private String code;

    /** Type de salle nécessaire (laboratoire, terrain...), le même que Salle.typeEquipement ; vide : une salle ordinaire. */
    @Column(name = "type_salle", length = 100)
    private String typeSalle;
}
