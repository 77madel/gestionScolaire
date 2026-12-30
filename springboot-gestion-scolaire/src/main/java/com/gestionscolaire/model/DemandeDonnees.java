package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.StatutDemandeDonnees;
import com.gestionscolaire.model.enums.TypeDemandeDonnees;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Demande d'une famille sur les données de son enfant, et la réponse de la direction (DCP-04). */
@Entity
@Table(name = "demande_donnees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemandeDonnees extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    /** Vide pour une demande faite sur papier. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "demandeur_id")
    private Utilisateur demandeur;

    @Column(name = "demandeur_nom", nullable = false, length = 150)
    private String demandeurNom;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TypeDemandeDonnees type;

    @Column(length = 1000)
    private String message;

    @Column(name = "recue_le", nullable = false)
    private LocalDateTime recueLe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutDemandeDonnees statut;

    @Column(length = 1000)
    private String reponse;

    @Column(name = "traitee_le")
    private LocalDateTime traiteeLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "traitee_par_id")
    private Utilisateur traiteePar;
}
