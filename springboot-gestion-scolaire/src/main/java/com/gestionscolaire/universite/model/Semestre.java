package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import com.gestionscolaire.model.Niveau;

import java.util.UUID;

/** Semestre S1 à S10 d'un parcours, rattaché à son niveau (L1 = S1 et S2, L2 = S3 et S4...). */
@Entity
@Table(name = "lmd_semestre")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Semestre extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parcours_id", nullable = false)
    private Parcours parcours;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "niveau_id", nullable = false)
    private Niveau niveau;

    /** 1 à 10 : S1, S2... */
    @Column(nullable = false)
    private Integer numero;

    public String code() {
        return "S" + numero;
    }
}
