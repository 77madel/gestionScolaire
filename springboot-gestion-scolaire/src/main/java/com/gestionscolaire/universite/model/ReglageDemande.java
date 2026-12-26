package com.gestionscolaire.universite.model;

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

/** Délais des demandes d'étudiants, fixés par la direction. */
@Entity
@Table(name = "univ_reglage_demande")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageDemande {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Jours laissés après la publication des résultats pour contester une note. */
    @Column(name = "contestation_jours", nullable = false)
    @Builder.Default
    private int contestationJours = 15;

    /** Jours laissés à un service avant que la demande remonte à son responsable. */
    @Column(name = "remontee_jours", nullable = false)
    @Builder.Default
    private int remonteeJours = 5;
}
