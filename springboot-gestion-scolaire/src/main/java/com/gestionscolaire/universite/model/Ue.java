package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Unité d'enseignement d'un semestre de la maquette. */
@Entity
@Table(name = "univ_ue")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ue extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "maquette_id", nullable = false, updatable = false)
    private UUID maquetteId;

    @Column(nullable = false)
    private int semestre;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String intitule;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NatureUe nature;

    @Column(nullable = false)
    private int credits;

    /** Groupe de choix d'une UE optionnelle : l'étudiant en retient une seule par groupe. */
    @Column(name = "groupe_option", length = 40)
    private String groupeOption;
}
