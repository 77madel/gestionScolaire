package com.gestionscolaire.acces;

import com.gestionscolaire.model.EntiteEtablissement;
import com.gestionscolaire.model.enums.Role;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/** Droits d'un rôle quand la direction de l'école les a changés. */
@Entity
@Table(name = "ecole_droits_role")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DroitsRole extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;

    /** Séparés par des virgules. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String droits;

    public Set<DroitEcole> droits() {
        return DroitEcole.lire(droits);
    }

    public void donner(Collection<DroitEcole> choisis) {
        droits = DroitEcole.ecrire(choisis);
    }
}
