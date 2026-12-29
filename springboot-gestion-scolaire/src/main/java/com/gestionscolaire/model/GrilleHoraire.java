package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.Vacation;
import jakarta.persistence.*;
import lombok.*;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Heures de cours de la semaine, pour toute l'école ou pour un cycle. Une demi-journée libre n'a simplement pas de plage. */
@Entity
@Table(name = "grille_horaire")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GrilleHoraire extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /** Vide : tous les cycles qui n'ont pas leurs propres horaires. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Cycle cycle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Vacation vacation;

    /** Durée d'un cours. */
    @Column(name = "duree_minutes", nullable = false)
    private int dureeMinutes;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "plage_horaire", joinColumns = @JoinColumn(name = "grille_id"))
    @Builder.Default
    private Set<PlageHoraire> plages = new LinkedHashSet<>();
}
