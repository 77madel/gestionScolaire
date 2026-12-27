package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** État demandé par la tutelle, au format choisi par l'université (EF-PIL-08). */
@Entity
@Table(name = "univ_modele_etat")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModeleEtat extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String titre;

    @Column(length = 500)
    private String entete;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AxeEtat lignes;

    @Enumerated(EnumType.STRING)
    @Column(name = "sous_lignes", length = 20)
    private AxeEtat sousLignes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AxeEtat colonnes;

    /** Faculté ou département ; absente pour toute l'université. */
    @Column(name = "unite_id")
    private UUID uniteId;
}
