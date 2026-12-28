package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Unité de l'organisation : faculté, institut, école ou département (EF-STR-01). */
@Entity
@Table(name = "univ_unite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Unite extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /** Unité mère, renseignée uniquement pour un département. */
    @Column(name = "parent_id")
    private UUID parentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeUnite type;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String intitule;

    @Column(nullable = false)
    private boolean archivee;
}
