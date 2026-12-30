package com.gestionscolaire.acces;

import com.gestionscolaire.model.enums.Role;

import java.util.UUID;

/** Rôle créé par la direction d'un établissement. base : type de compte de ceux qui l'ont. */
public record RoleCree(UUID id, String nom, Role base) {
}
