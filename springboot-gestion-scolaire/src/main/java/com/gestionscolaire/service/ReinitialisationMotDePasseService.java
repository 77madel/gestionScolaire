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

    /**
     * Crée un lien d'activation à usage unique (48 h par défaut) pour un compte qui vient d'être
     * créé : le titulaire y choisit lui-même son mot de passe, qui ne circule donc jamais par
     * e-mail (étape 7). Même page et même jeton que la réinitialisation.
     */
    String creerLienActivation(com.gestionscolaire.model.Utilisateur utilisateur);
}
