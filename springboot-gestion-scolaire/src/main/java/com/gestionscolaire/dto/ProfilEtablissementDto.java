package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ProfilEtablissement;

import java.util.Set;

/**
 * Profil de l'établissement de la requête et cycles qu'il autorise (GET /api/etablissement/profil).
 * Chargé par l'interface à la connexion ; enrichi à l'étape 2 (modules actifs, libellés).
 */
public record ProfilEtablissementDto(
        ProfilEtablissement profil,
        Set<Cycle> cyclesAutorises
) {
    public static ProfilEtablissementDto de(ProfilEtablissement profil) {
        return new ProfilEtablissementDto(profil, profil.cyclesAutorises());
    }
}
