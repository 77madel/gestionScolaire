package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/** Élément constitutif d'une UE, avec son coefficient et ses volumes horaires. */
@Entity
@Table(name = "univ_ec")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ec extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "maquette_id", nullable = false, updatable = false)
    private UUID maquetteId;

    @Column(name = "ue_id", nullable = false, updatable = false)
    private UUID ueId;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String intitule;

    @Column(nullable = false)
    private BigDecimal coefficient;

    @Column(name = "heures_cm", nullable = false)
    private int heuresCm;

    @Column(name = "heures_td", nullable = false)
    private int heuresTd;

    @Column(name = "heures_tp", nullable = false)
    private int heuresTp;

    /** Travail personnel de l'étudiant. */
    @Column(name = "heures_tpe", nullable = false)
    private int heuresTpe;

    /** Part du contrôle continu propre à cet EC, en %. Absente : celle de la maquette. */
    @Column(name = "poids_controle_continu")
    private Integer poidsControleContinu;
}
