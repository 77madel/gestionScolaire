package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/** Unité ou formation à laquelle un compte est limité ; un compte peut en avoir plusieurs, aucune veut dire toute l'université. */
@Entity
@Table(name = "univ_limite_compte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LimiteCompte extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private UUID utilisateurId;

    /** Une faculté comprend ses départements. */
    @Column(name = "unite_id", updatable = false)
    private UUID uniteId;

    @Column(name = "formation_id", updatable = false)
    private UUID formationId;
}
