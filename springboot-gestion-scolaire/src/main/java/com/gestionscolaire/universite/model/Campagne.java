package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/** Campagne d'admission d'une formation, à un niveau d'entrée (EF-ADM-01). */
@Entity
@Table(name = "univ_campagne")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Campagne extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    @Column(nullable = false, updatable = false)
    private int niveau;

    @Column(nullable = false)
    private LocalDate debut;

    @Column(nullable = false)
    private LocalDate fin;

    @Column(nullable = false)
    private int capacite;

    /** Le public voit la campagne et y dépose ses candidatures (EF-ADM-02). */
    @Column(name = "en_ligne", nullable = false)
    private boolean enLigne;

    /** Part de chaque critère dans le classement des candidats ; leur somme fait 100 (EF-ADM-06). */
    @Builder.Default
    @Column(name = "poids_moyenne", nullable = false)
    private int poidsMoyenne = 100;

    @Column(name = "poids_mention", nullable = false)
    private int poidsMention;

    @Column(name = "poids_serie", nullable = false)
    private int poidsSerie;

    /** Un diplôme récent rapporte plus de points. */
    @Column(name = "poids_anciennete", nullable = false)
    private int poidsAnciennete;

    /** Séries du diplôme qui rapportent les points de la série, séparées par des virgules. */
    @Column(name = "series_preferees", length = 300)
    private String seriesPreferees;
}
