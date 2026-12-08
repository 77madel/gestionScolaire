package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Role;

/** Nombre de comptes d'un rôle donné, tous établissements confondus - cf. StatistiquesPlateformeDto. */
public record ComptageRoleDto(Role role, long total) {}
