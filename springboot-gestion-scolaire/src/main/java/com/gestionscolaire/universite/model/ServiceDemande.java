package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.enums.Role;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** Service qui reçoit une demande, et la personne à qui elle remonte quand il ne répond pas (EF-REC-03). */
@Getter
@RequiredArgsConstructor
public enum ServiceDemande {
    /** Les enseignants du cours contesté. */
    ENSEIGNANT("l'enseignant du cours", Role.ENSEIGNANT, Role.RESPONSABLE_PEDAGOGIQUE),
    PEDAGOGIE("le responsable pédagogique", Role.RESPONSABLE_PEDAGOGIQUE, Role.ADMINISTRATEUR),
    SCOLARITE("la scolarité", Role.SECRETARIAT, Role.ADMINISTRATEUR),
    DIRECTION("la direction", Role.ADMINISTRATEUR, Role.ADMINISTRATEUR);

    private final String libelle;
    private final Role role;
    private final Role superieur;

    public static List<ServiceDemande> lire(String circuit) {
        return Arrays.stream(circuit.split(",")).map(ServiceDemande::valueOf).toList();
    }

    public static String ecrire(Collection<ServiceDemande> circuit) {
        return circuit.stream().map(Enum::name).collect(Collectors.joining(","));
    }
}
