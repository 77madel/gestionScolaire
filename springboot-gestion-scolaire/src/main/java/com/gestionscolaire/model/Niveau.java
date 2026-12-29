package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Cycle;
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

    @Column(nullable = false, length = 50)
    private String libelle;

    /** Ordre de progression, utilisé pour déterminer le niveau supérieur lors du passage. */
    @Column(nullable = false)
    private Integer ordre;

    /**
     * Cycle d'enseignement du niveau : détermine les règles de notation, de période et de fin
     * d'année qui s'appliquent à ses classes. Doit appartenir au profil de l'établissement.
     * (L'ancien texte libre est conservé en base dans niveau.cycle_libelle - cf. V56.)
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Cycle cycle;

    /** Notes et moyennes sur 10 ou sur 20 ; vide : comme le cycle. */
    private Integer bareme;
}
