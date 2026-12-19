package com.gestionscolaire.service;

import com.gestionscolaire.model.Utilisateur;

/**
 * Compte créé par UtilisateurService.genererCompteSansEnvoi() - déjà persisté, mais sans
 * identifiants encore envoyés : l'appelant finit de persister ses propres entités liées avant
 * d'appeler envoyerIdentifiants(), qui envoie un lien d'activation (étape 7, plus de mot de passe
 * en clair).
 */
public record CompteGenere(Utilisateur utilisateur) {
}
