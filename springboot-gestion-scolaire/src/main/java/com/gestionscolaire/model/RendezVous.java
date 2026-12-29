package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.time.*;
import java.util.UUID;

/** Rendez-vous, convocation ou réunion, avec la réponse du parent (COM-10). */
@Entity
@Table(name = "rendez_vous")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RendezVous extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tuteur_id", nullable = false)
    private Tuteur tuteur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TypeRendezVous type;

    @Column(name = "date_heure", nullable = false)
    private LocalDateTime dateHeure;

    @Column(nullable = false)
    private String objet;

    /** ECOLE ou PARENT. */
    @Column(name = "demande_par", nullable = false, length = 8)
    private String demandePar;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutRendezVous statut;

    /** Ce que l'autre a répondu. */
    private String reponse;

    @Column(name = "repondu_le")
    private LocalDateTime reponduLe;

    @Column(name = "cree_par_id")
    private UUID creeParId;

    @Column(name = "cree_le", nullable = false)
    private LocalDateTime creeLe;
}
