package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Salle de cours et ses caractéristiques.
 */
@Entity
@Table(name = "salle")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Salle extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String nom;

    @Column(nullable = false)
    private Integer capacite;

    /** Ex. Labo, Informatique. */
    @Column(name = "type_equipement", length = 100)
    private String typeEquipement;
}
