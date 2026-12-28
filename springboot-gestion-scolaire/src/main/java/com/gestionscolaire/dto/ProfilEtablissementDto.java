package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.model.enums.ProfilEtablissement;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Profil de l'établissement de la requête (GET /api/etablissement/profil), chargé par l'interface
 * à la connexion : cycles autorisés, modules actifs et vocabulaire à afficher.
 */
public record ProfilEtablissementDto(
        ProfilEtablissement profil,
        Set<Cycle> cyclesAutorises,
        Set<Module> modulesActifs,
        Map<String, String> libelles,
        /** Minutes sans activité avant déconnexion automatique de l'interface. */
        Integer delaiInactiviteMinutes,
        UUID etablissementId
) {}
