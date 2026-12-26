package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Prêt d'un exemplaire à un étudiant ou à un enseignant (EF-BIB-02). */
@Entity
@Table(name = "univ_pret")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Pret extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "exemplaire_id", nullable = false, updatable = false)
    private UUID exemplaireId;

    @Column(name = "eleve_id", updatable = false)
    private UUID eleveId;

    @Column(name = "enseignant_id", updatable = false)
    private UUID enseignantId;

    @Column(name = "sorti_le", nullable = false, updatable = false)
    private LocalDateTime sortiLe;

    @Column(name = "sorti_par_id", updatable = false)
    private UUID sortiParId;

    @Column(nullable = false)
    private LocalDate echeance;

    @Column(nullable = false)
    private int prolongations;

    /** Dernier message envoyé au lecteur ; vidé à chaque prolongation. */
    @Column(name = "rappele_le")
    private LocalDate rappeleLe;

    /** Le prêt d'un livre perdu reste ouvert tant qu'il n'est pas retrouvé, remplacé ou payé. */
    @Column(name = "perdu_le")
    private LocalDateTime perduLe;

    @Column(name = "rendu_le")
    private LocalDateTime renduLe;

    @Column(name = "rendu_par_id")
    private UUID renduParId;

    @Column(length = 500)
    private String observation;
}
