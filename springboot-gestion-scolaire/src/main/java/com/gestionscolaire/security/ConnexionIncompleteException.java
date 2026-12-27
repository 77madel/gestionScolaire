package com.gestionscolaire.security;

import lombok.Getter;

/** Le mot de passe est bon, mais la session ne s'ouvre pas encore. */
@Getter
public class ConnexionIncompleteException extends RuntimeException {

    private final transient EtapeConnexion etape;

    public ConnexionIncompleteException(EtapeConnexion etape) {
        super(etape.message());
        this.etape = etape;
    }
}
