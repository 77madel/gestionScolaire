package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Dossier administratif d'un enseignant ; son identité et ses contacts sont dans sa fiche (EF-ENS-01). */
@Entity
@Table(name = "univ_dossier_enseignant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DossierEnseignant extends EntiteEtablissement {

    @Id
    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatutEnseignant statut;

    @Column(length = 100)
    private String grade;

    @Column(length = 200)
    private String diplome;

    /** Employeur principal d'un vacataire ou d'un missionnaire. */
    @Column(length = 150)
    private String organisme;

    @Column(length = 200)
    private String adresse;

    /** Compte bancaire ou numéro de mobile money. */
    @Column(length = 200)
    private String paiement;

    /** Remplace celle du statut : décharge, temps partiel. */
    @Column(name = "heures_dues")
    private Integer heuresDues;

    @Column(name = "heures_max")
    private Integer heuresMax;
}
