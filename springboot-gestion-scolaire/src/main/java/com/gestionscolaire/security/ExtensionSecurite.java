package com.gestionscolaire.security;

import com.gestionscolaire.model.Utilisateur;

import java.util.Optional;

/**
 * Contrôles de sécurité propres à un type d'établissement, ajoutés à ceux du socle. Chaque méthode ne fait rien
 * pour un compte d'un autre type d'établissement.
 */
public interface ExtensionSecurite {

    /** Appelée une fois le mot de passe vérifié ; vide si la session peut s'ouvrir. code : null au premier envoi. */
    Optional<EtapeConnexion> avantOuverture(Utilisateur utilisateur, String code);

    void sessionOuverte(Utilisateur utilisateur);

    /** Refuse, par une exception, de prolonger une session qui ne remplit plus les conditions. */
    void avantProlongation(Utilisateur utilisateur);

    /** Adresse de la requête en cours, à garder dans le journal ; null s'il ne faut pas la garder. */
    String adresseAJournaliser(Utilisateur auteur);

    /** Le compte connecté a demandé une page que son rôle n'ouvre pas. */
    void accesRefuse(String methode, String chemin);

    /** Droit du compte connecté sur une adresse ; vide si les règles habituelles de SecurityConfig décident. */
    Optional<Boolean> autorise(String login, String methode, String chemin);

    /** Refuse, par une exception, un mot de passe trop faible pour ce compte. */
    void verifierMotDePasse(Utilisateur utilisateur, String motDePasse);

    /** Refuse, par une exception, de fermer ou de changer le rôle d'un compte indispensable. */
    void avantPerteDAcces(Utilisateur utilisateur);
}
