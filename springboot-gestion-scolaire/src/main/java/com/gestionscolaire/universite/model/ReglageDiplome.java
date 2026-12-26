package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Conditions et mentions des diplômes, fixées par la direction. */
@Entity
@Table(name = "univ_reglage_diplome")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageDiplome {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Tous les frais d'inscription doivent être payés. */
    @Column(name = "solde_exige", nullable = false)
    private boolean soldeExige;

    /** Services dont la scolarité confirme l'accord, un par ligne. */
    @Column(name = "quitus", nullable = false, length = 1000)
    private String quitus;

    @Enumerated(EnumType.STRING)
    @Column(name = "moyenne_sur", nullable = false, length = 15)
    private MoyenneSur moyenneSur;

    /** « seuil nom », une mention par ligne. */
    @Column(name = "mentions", nullable = false, length = 1000)
    private String mentions;
}
