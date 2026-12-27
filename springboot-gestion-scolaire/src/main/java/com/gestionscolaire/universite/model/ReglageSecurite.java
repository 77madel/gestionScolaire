package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.enums.Role;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Comptes soumis à la double authentification (EF-SEC-04). Sans réglage, personne ne l'est. */
@Entity
@Table(name = "univ_reglage_securite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageSecurite {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Séparés par des virgules. */
    @Column(nullable = false, length = 200)
    @Builder.Default
    private String roles = "";

    @Column(nullable = false)
    private boolean jurys;

    public List<Role> listeRoles() {
        return Arrays.stream(roles.split(",")).filter(r -> !r.isEmpty()).map(Role::valueOf).toList();
    }
}
