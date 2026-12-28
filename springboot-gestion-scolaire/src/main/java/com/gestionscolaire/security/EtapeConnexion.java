package com.gestionscolaire.security;

import java.util.List;

/**
 * Ce qui manque encore pour ouvrir la session d'un compte dont le mot de passe est bon.
 * qr (image PNG en base64), cle et codesSecours : seulement quand le compte relie son téléphone pour la première fois.
 */
public record EtapeConnexion(Etape etape, String message, String qr, String cle, List<String> codesSecours) {

    public enum Etape { CODE, ENROLEMENT }

    public static EtapeConnexion message(Etape etape, String message) {
        return new EtapeConnexion(etape, message, null, null, null);
    }
}
