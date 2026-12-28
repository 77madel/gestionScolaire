package com.gestionscolaire.gateway;

public interface EmailGateway {
    /** Envoie un e-mail ; renvoie true si l'envoi a réussi (accepté par le serveur SMTP). */
    boolean envoyer(String destinataire, String sujet, String contenu);

    /** Vrai si les réglages d'envoi sont renseignés ; sinon, chaque envoi échoue. */
    default boolean estConfiguree() {
        return true;
    }
}
