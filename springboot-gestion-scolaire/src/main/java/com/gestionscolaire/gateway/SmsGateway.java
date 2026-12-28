package com.gestionscolaire.gateway;

public interface SmsGateway {
    /** Envoie un SMS ; renvoie true si l'envoi a réussi. */
    boolean envoyer(String telephone, String message);

    /** Vrai si les réglages d'envoi sont renseignés ; sinon, chaque envoi échoue. */
    default boolean estConfiguree() {
        return true;
    }
}
