package com.gestionscolaire.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Choix de l'école pour la discipline, les signalements et les contrats. */
@Entity
@Table(name = "reglage_vie_scolaire")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageVieScolaire {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Reçoit les signalements ; vide : la page n'est pas ouverte. */
    @Column(name = "referent_id")
    private UUID referentId;

    /** Nombre d'incidents d'une période qui met un élève sur la liste du conseil de discipline. */
    @Column(name = "incidents_conseil", nullable = false)
    @Builder.Default
    private int incidentsConseil = 3;

    /** Vrai : la direction valide aussi les avertissements et les retenues. */
    @Column(name = "sanctions_par_direction", nullable = false)
    private boolean sanctionsParDirection;

    @Column(name = "alerte_contrat_jours", nullable = false)
    @Builder.Default
    private int alerteContratJours = 30;
}
