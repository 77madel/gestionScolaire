package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Tailles acceptées, fixées par la direction (EF-CRS-01). */
@Entity
@Table(name = "univ_reglage_cours")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageCours {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Taille maximale d'un document de l'enseignant, en Mo. */
    @Column(name = "support_mo", nullable = false)
    @Builder.Default
    private int supportMo = 20;

    /** Taille maximale d'un travail remis par un étudiant, en Mo. */
    @Column(name = "depot_mo", nullable = false)
    @Builder.Default
    private int depotMo = 10;
}
