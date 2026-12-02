package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypeInscription;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Inscription d'un élève dans une classe pour une année scolaire donnée.
 * Contrainte : un élève ne peut avoir qu'une inscription active par année scolaire
 * (index unique combiné eleve_id + annee_scolaire_id géré au niveau de la migration SQL).
 */
@Entity
@Table(name = "inscription",
        uniqueConstraints = @UniqueConstraint(columnNames = {"eleve_id", "annee_scolaire_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Inscription extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeInscription type;

    @Column(name = "date_inscription", nullable = false)
    private LocalDate dateInscription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutDossier statut;

    @Column(name = "pieces_justificatives", length = 255)
    private String piecesJustificatives;

    @Column(name = "frais_payes")
    private Boolean fraisPayes;

    /** Motif renseigné quand le dossier est marqué INCOMPLET ou REJETE - cf. INS-06. */
    @Column(name = "motif_statut", length = 255)
    private String motifStatut;
}
