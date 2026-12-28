package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Décision qui reconnaît des UE à un étudiant, à partir de l'année de son inscription (EF-ADM-10). */
@Entity
@Table(name = "univ_equivalence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Equivalence extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 12)
    private NatureEquivalence nature;

    /** Établissement et études d'origine. */
    @Column(nullable = false, updatable = false, length = 200)
    private String origine;

    /** Numéro de la décision ou des procès-verbaux. */
    @Column(nullable = false, updatable = false, length = 200)
    private String reference;

    @Column(name = "decidee_le", nullable = false, updatable = false)
    private LocalDate decideeLe;

    @Column(updatable = false, length = 500)
    private String commentaire;

    @Column(updatable = false)
    private String fichier;

    @Column(name = "nom_fichier", updatable = false)
    private String nomFichier;

    @Column(name = "saisie_le", nullable = false, updatable = false)
    private LocalDateTime saisieLe;

    @Column(name = "saisie_par_id", updatable = false)
    private UUID saisieParId;
}
