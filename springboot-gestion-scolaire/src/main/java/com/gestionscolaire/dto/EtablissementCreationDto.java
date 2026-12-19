package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.ProfilEtablissement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Création d'un nouvel établissement accompagnée de son premier compte administrateur. */
public record EtablissementCreationDto(
        @Valid @NotNull EtablissementDto etablissement,
        /** Cycles que l'établissement pourra ouvrir : choix obligatoire, verrouillé dès la première inscription. */
        @NotNull ProfilEtablissement profil,
        @Valid @NotNull PremierAdminDto premierAdmin
) {}
