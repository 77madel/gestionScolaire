package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Niveau/année d'études (ex. "Première année").
 */
@Entity
@Table(name = "niveau")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Niveau extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String libelle;

    /** Ordre de progression, utilisé pour déterminer le niveau supérieur lors du passage. */
    @Column(nullable = false)
    private Integer ordre;

    /** Ex. Primaire, Collège, Lycée. */
    @Column(length = 50)
    private String cycle;
}
