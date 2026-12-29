package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.time.*;
import java.util.UUID;

/** Appel, messages et alertes d'absence, choisis par l'école. */
@Entity
@Table(name = "reglage_absence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageAbsence {

    /** Une seule ligne par école : elle porte son identifiant. */
    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    @Column(name = "messages_actifs", nullable = false)
    @Builder.Default
    private boolean messagesActifs = true;

    @Column(name = "messages_retard", nullable = false)
    @Builder.Default
    private boolean messagesRetard = true;

    /** Minutes pour corriger une erreur avant que la famille soit prévenue. */
    @Column(name = "delai_correction", nullable = false)
    @Builder.Default
    private int delaiCorrection = 30;

    @Column(name = "rappels_actifs", nullable = false)
    @Builder.Default
    private boolean rappelsActifs = true;

    /** Minutes après le début du cours : rappel à l'enseignant. */
    @Column(name = "rappel_minutes", nullable = false)
    @Builder.Default
    private int rappelMinutes = 15;

    /** Puis la surveillance est prévenue. */
    @Column(name = "signalement_minutes", nullable = false)
    @Builder.Default
    private int signalementMinutes = 30;

    /** Au premier cycle, un appel le matin et un l'après-midi. */
    @Column(name = "demi_journee_cycle1", nullable = false)
    @Builder.Default
    private boolean demiJourneeCycle1 = true;

    /** Absences non justifiées en 30 jours qui font craindre un décrochage. */
    @Column(name = "decrochage_absences", nullable = false)
    @Builder.Default
    private int decrochageAbsences = 5;

    /** Points perdus d'un bulletin à l'autre. */
    @Column(name = "decrochage_baisse", nullable = false)
    @Builder.Default
    private int decrochageBaisse = 3;
}
