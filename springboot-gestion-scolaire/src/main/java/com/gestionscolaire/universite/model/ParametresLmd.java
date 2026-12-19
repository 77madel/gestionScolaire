package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Réglages LMD d'un établissement. Valeurs par défaut : UE acquise à 10/20, compensation entre
 * les UE d'un même semestre, meilleure note retenue au rattrapage, passage conditionnel jusqu'à
 * 15 crédits de dette.
 */
@Entity
@Table(name = "lmd_parametres")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParametresLmd {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    @Column(name = "seuil_validation", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal seuilValidation = BigDecimal.TEN;

    @Column(nullable = false)
    @Builder.Default
    private Boolean compensation = Boolean.TRUE;

    @Enumerated(EnumType.STRING)
    @Column(name = "regle_rattrapage", nullable = false, length = 20)
    @Builder.Default
    private RegleRattrapage regleRattrapage = RegleRattrapage.MEILLEURE_NOTE;

    @Column(name = "dette_credits_max", nullable = false)
    @Builder.Default
    private Integer detteCreditsMax = 15;

    public static ParametresLmd parDefaut(UUID etablissementId) {
        return ParametresLmd.builder().etablissementId(etablissementId).build();
    }
}
