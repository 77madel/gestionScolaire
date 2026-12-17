package com.gestionscolaire.service;

import com.gestionscolaire.model.Utilisateur;

/**
 * Compte créé par UtilisateurService.genererCompteSansEnvoi() - déjà persisté, mais sans
 * identifiants encore envoyés. Porte le mot de passe en clair (jamais stocké) le temps que
 * l'appelant finisse de persister ses propres entités liées, avant d'appeler envoyerIdentifiants().
 */
public record CompteGenere(Utilisateur utilisateur, String motDePasseClair) {
}
