package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/** Élément constitutif d'une UE (ECUE) : la matière réellement notée, avec son coefficient dans l'UE. */
@Entity
@Table(name = "lmd_ecue")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ecue extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ue_id", nullable = false)
    private UniteEnseignement ue;

    @Column(nullable = false, length = 150)
    private String libelle;

    @Column(nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal coefficient = BigDecimal.ONE;
}
