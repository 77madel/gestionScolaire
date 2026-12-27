package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Rôle composé donné à un compte, à la place de celui de base. */
@Entity
@Table(name = "univ_role_compte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoleCompte extends EntiteEtablissement {

    @Id
    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private UUID utilisateurId;

    @Column(name = "role_id", nullable = false)
    private UUID roleId;
}
