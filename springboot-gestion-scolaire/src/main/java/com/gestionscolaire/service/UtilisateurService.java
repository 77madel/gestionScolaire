package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface UtilisateurService {
    Utilisateur create(Utilisateur utilisateur);
    /**
     * Génère un mot de passe, l'envoie par e-mail au titulaire du compte (jamais par une autre
     * voie) et marque le compte comme devant changer ce mot de passe à la première connexion -
     * cf. Utilisateur.motDePasseAChanger / JwtAuthenticationFilter.
     */
    Utilisateur creerAvecMotDePasseGenere(Utilisateur utilisateur);
    /**
     * Même création (validations + persistance immédiate) que creerAvecMotDePasseGenere(), mais
     * sans envoyer l'e-mail d'identifiants - à utiliser quand l'appelant doit encore persister une
     * autre entité liée (ex. Tuteur, Enseignant) : envoyer l'e-mail seulement une fois cette autre
     * persistance garantie réussie évite d'annoncer un compte qui, si elle échoue, n'existera
     * jamais (cf. envoyerIdentifiants).
     */
    CompteGenere genererCompteSansEnvoi(Utilisateur utilisateur);
    /**
     * Envoie l'identifiant et un lien d'activation (usage unique, 48 h) d'un compte déjà créé via
     * genererCompteSansEnvoi() - jamais de mot de passe en clair (étape 7).
     */
    void envoyerIdentifiants(Utilisateur utilisateur);
    /** Nouveau lien ou nouveau code pour un compte jamais ouvert, ou pour un compte sans e-mail dont le titulaire a oublié son mot de passe. */
    Utilisateur renvoyerIdentifiants(UUID id);
    /** Vrai si un compte sans e-mail peut s'ouvrir avec ce téléphone : dans une école seulement. */
    boolean telephoneSuffit(String telephone);
    /** Refuse un dernier jour d'accès déjà passé. */
    void verifierFinAcces(LocalDate finAcces);
    /**
     * Génère un identifiant de connexion unique à partir du nom/prénom (ex. "jdupont", "jdupont2"
     * si déjà pris) - évite de devoir en inventer et en vérifier l'unicité manuellement à chaque
     * création de compte.
     */
    String genererLoginUnique(String prenom, String nom);
    Utilisateur update(UUID id, Utilisateur utilisateur);
    Utilisateur findById(UUID id);
    Utilisateur findByLogin(String login);
    List<Utilisateur> findAll();
    List<Utilisateur> findByRole(Role role);
    Page<Utilisateur> findByRole(Role role, Pageable pageable);
    Page<Utilisateur> findAll(Pageable pageable);
    void desactiverCompte(UUID id);
    void activerCompte(UUID id);
    void deleteById(UUID id);

    /** Comptes soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    List<Utilisateur> findSupprimes();

    /** Annule une suppression : le compte redevient visible et peut de nouveau se connecter. */
    Utilisateur restaurer(UUID id);
}
