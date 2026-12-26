package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Formation proposée par une unité ; son contenu est décrit par ses maquettes. */
@Entity
@Table(name = "univ_formation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Formation extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "unite_id", nullable = false)
    private UUID uniteId;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String intitule;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Diplome diplome;

    @Column(length = 120)
    private String domaine;

    @Column(length = 120)
    private String mention;

    @Column(length = 120)
    private String specialite;

    @Column(name = "nombre_semestres", nullable = false)
    private int nombreSemestres;

    @Column(nullable = false)
    private boolean archivee;

    /** Ce que le diplômé sait faire : le supplément au diplôme le reprend. */
    @Column(length = 3000)
    private String competences;
}
