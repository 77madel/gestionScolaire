package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Limite de SMS de l'université (EF-POR-08). */
@Entity
@Table(name = "univ_reglage_message")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageMessage {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** SMS par mois ; null : sans limite. */
    @Column(name = "sms_plafond")
    private Integer smsPlafond;

    /** Part de la limite, en %, à partir de laquelle la direction est prévenue. */
    @Column(name = "sms_alerte", nullable = false)
    @Builder.Default
    private int smsAlerte = 80;

    /** Premier jour du mois pour lequel la direction a déjà été prévenue. */
    @Column(name = "alerte_le")
    private LocalDate alerteLe;
}
