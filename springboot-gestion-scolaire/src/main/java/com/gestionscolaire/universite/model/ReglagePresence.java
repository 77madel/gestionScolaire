package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Règles de présence fixées par la direction. */
@Entity
@Table(name = "univ_reglage_presence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglagePresence {

    /** Tant que la direction n'a rien réglé : l'appel se ferme à la fin du cours, aucun seuil. */
    public static final int DELAI_PAR_DEFAUT = 0;

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Heures laissées à l'enseignant après la fin de la séance ; ensuite, seul le personnel saisit, avec un motif. */
    @Column(name = "delai_heures", nullable = false)
    @Builder.Default
    private int delaiHeures = DELAI_PAR_DEFAUT;

    /** En % des heures prévues d'un EC ; null si le règlement ne prévoit pas d'exclusion. */
    @Column(name = "seuil_alerte")
    private Integer seuilAlerte;

    @Column(name = "seuil_exclusion")
    private Integer seuilExclusion;
}
