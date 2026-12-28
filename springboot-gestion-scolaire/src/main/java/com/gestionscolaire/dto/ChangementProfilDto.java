package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.ProfilEtablissement;
import jakarta.validation.constraints.NotNull;

/** Corps de PUT /api/etablissement/{id}/profil (SUPER_ADMIN). */
public record ChangementProfilDto(@NotNull ProfilEtablissement profil) {}
