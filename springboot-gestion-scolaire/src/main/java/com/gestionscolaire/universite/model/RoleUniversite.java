package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import com.gestionscolaire.model.enums.Role;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Rôle composé par la direction, ou, sans nom, droits de tous les comptes d'un rôle de base. */
@Entity
@Table(name = "univ_role")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoleUniversite extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private Role base;

    @Column(length = 60)
    private String nom;

    @Column(name = "droits", nullable = false, columnDefinition = "TEXT")
    private String codes;

    public Set<Droit> droits() {
        EnumSet<Droit> droits = EnumSet.noneOf(Droit.class);
        Arrays.stream(codes.split(",")).filter(c -> !c.isEmpty()).map(Droit::valueOf).forEach(droits::add);
        return droits;
    }

    public void donner(Collection<Droit> droits) {
        codes = Droit.completer(droits).stream().map(Droit::name).collect(Collectors.joining(","));
    }
}
