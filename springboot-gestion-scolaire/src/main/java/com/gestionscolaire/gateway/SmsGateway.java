package com.gestionscolaire.gateway;

public interface SmsGateway {
    /** Envoie un SMS ; renvoie true si l'envoi a réussi. */
    boolean envoyer(String telephone, String message);
}
