package com.gestionscolaire.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Vue plateforme (écran SUPER_ADMIN) : un établissement parmi tous, sans son détail de configuration. */
public record EtablissementResumeDto(
        UUID id,
        String nom,
        boolean statutActif,
        LocalDateTime dateCreation,
        long nombreUtilisateurs
) {}
