package com.gestionscolaire.service;

/** Flux self-service "mot de passe oublié" - cf. plan "Mot de passe oublié". */
public interface ReinitialisationMotDePasseService {

    /**
     * Déclenche l'envoi d'un e-mail de réinitialisation si l'identifiant (login ou e-mail)
     * correspond à un compte avec une adresse e-mail renseignée. Ne révèle jamais si
     * l'identifiant existe ou non - toujours silencieux côté appelant.
     */
    void demander(String identifiant);

    /**
     * Valide le jeton et affecte le nouveau mot de passe.
     *
     * @throws com.gestionscolaire.exception.RegleGestionException si le jeton est introuvable,
     *         déjà utilisé ou expiré.
     */
    void reinitialiser(String token, String nouveauMotDePasse);
}
