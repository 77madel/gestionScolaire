package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Coordonnées qu'un étudiant tient à jour ; son adresse est dans son dossier commun (Eleve). */
@Entity
@Table(name = "univ_coordonnees")
@Getter
@Setter
@NoArgsConstructor
public class Coordonnees extends EntiteEtablissement {

    @Id
    @Column(name = "eleve_id", updatable = false, nullable = false)
    private UUID eleveId;

    @Column(nullable = false, length = 20)
    private String telephone;

    @Column(length = 150)
    private String email;

    @Column(name = "garant_nom", length = 150)
    private String garantNom;

    @Enumerated(EnumType.STRING)
    @Column(name = "garant_lien", length = 15)
    private LienGarant garantLien;

    @Column(name = "garant_telephone", length = 20)
    private String garantTelephone;

    @Column(name = "mise_a_jour_le", nullable = false)
    private LocalDateTime miseAJourLe;
}
