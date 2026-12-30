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

/** Rôle créé par la direction d'une école : un nom, des droits, et le type de compte dont il est parti. */
@Entity
@Table(name = "ecole_role")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoleEcole extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private Role base;

    @Column(nullable = false, length = 60)
    private String nom;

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
