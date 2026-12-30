package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Lien entre un élève et l'un de ses responsables, avec ce que celui-ci reçoit. */
@Entity
@Table(name = "eleve_tuteur")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EleveTuteur extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tuteur_id", nullable = false)
    private Tuteur tuteur;

    /** Père, Mère, Tuteur légal, Logeur... */
    @Column(name = "lien_parente", nullable = false, length = 50)
    private String lienParente;

    @Column(name = "tuteur_principal", nullable = false)
    @Builder.Default
    private Boolean tuteurPrincipal = Boolean.FALSE;

    @Column(name = "recoit_bulletin", nullable = false)
    @Builder.Default
    private Boolean recoitBulletin = Boolean.TRUE;

    /** Absences et retards. */
    @Column(name = "recoit_alertes", nullable = false)
    @Builder.Default
    private Boolean recoitAlertes = Boolean.TRUE;

    @Column(name = "responsable_paiement", nullable = false)
    @Builder.Default
    private Boolean responsablePaiement = Boolean.FALSE;
}
