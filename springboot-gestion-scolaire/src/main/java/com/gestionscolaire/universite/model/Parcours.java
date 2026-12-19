package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import com.gestionscolaire.model.Classe;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Offre de formation : domaine, mention et parcours (ex. Sciences et technologies / Informatique / Génie logiciel). */
@Entity
@Table(name = "lmd_parcours")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Parcours extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String domaine;

    @Column(nullable = false, length = 120)
    private String mention;

    @Column(nullable = false, length = 120)
    private String libelle;

    /** Groupes qui suivent ce parcours ; vide = tous les groupes du niveau de chaque semestre. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "lmd_parcours_classe",
            joinColumns = @JoinColumn(name = "parcours_id"),
            inverseJoinColumns = @JoinColumn(name = "classe_id"))
    @Builder.Default
    private Set<Classe> groupes = new HashSet<>();
}
