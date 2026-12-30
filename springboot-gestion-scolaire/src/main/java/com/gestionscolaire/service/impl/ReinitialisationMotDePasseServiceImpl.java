package com.gestionscolaire.service.impl;

import com.gestionscolaire.security.Empreinte;
import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import com.gestionscolaire.exception.LienExpireException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.model.TokenReinitialisationMotDePasse;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.RefreshTokenRepository;
import com.gestionscolaire.repository.TokenReinitialisationMotDePasseRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.ReinitialisationMotDePasseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Jamais d'exception ni de différence de comportement observable selon qu'un identifiant existe
 * ou non côté demander() - cf. plan "Mot de passe oublié" (anti-énumération de comptes).
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class ReinitialisationMotDePasseServiceImpl implements ReinitialisationMotDePasseService {

    private static final int DEMANDES_PAR_HEURE = 3;

    private final TokenReinitialisationMotDePasseRepository tokenRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailGateway emailGateway;
    private final ObjectProvider<ExtensionSecurite> extensionSecurite;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.securite.reinitialisation-expiration-minutes}")
    private long expirationMinutes;

    @Value("${app.securite.activation-expiration-heures:48}")
    private long activationExpirationHeures;

    @Override
    public void demander(String identifiant) {
        Optional<Utilisateur> utilisateurOpt = utilisateurRepository.findByLogin(identifiant)
                .or(() -> utilisateurRepository.findByEmail(identifiant));
        if (utilisateurOpt.isEmpty()) {
            log.info("Demande de réinitialisation pour un identifiant inconnu (aucun e-mail envoyé).");
            return;
        }
        Utilisateur utilisateur = utilisateurOpt.get();
        if (utilisateur.getEmail() == null || utilisateur.getEmail().isBlank()) {
            log.warn("Compte {} sans e-mail : réinitialisation impossible.", utilisateur.getLogin());
            return;
        }

        // Personne ne remplit la boîte d'un autre de demandes.
        if (tokenRepository.countByUtilisateurIdAndDateCreationAfter(utilisateur.getId(), LocalDateTime.now().minusHours(1)) >= DEMANDES_PAR_HEURE) {
            log.warn("Compte {} : trop de demandes de réinitialisation en une heure.", utilisateur.getLogin());
            return;
        }

        String token = nouveauJeton(utilisateur, LocalDateTime.now().plusMinutes(expirationMinutes));

        // Le frontend Angular utilise HashLocationStrategy (cf. app.config.ts) : toute route doit
        // être précédée de "#", sinon le routeur ne voit aucune route dans l'URL et retombe sur la
        // racine (AuthGuard renvoie alors vers /authentication/signin) - cf. incident "la page de
        // réinitialisation renvoie vers la connexion".
        String lien = frontendUrl + "/#/authentication/reset?token=" + token;
        boolean envoye = emailGateway.envoyer(utilisateur.getEmail(), "Réinitialisation de votre mot de passe",
                "Bonjour " + utilisateur.getPrenom() + " " + utilisateur.getNom() + ",\n\n"
                        + "Vous avez demandé la réinitialisation de votre mot de passe.\n\n"
                        + "Cliquez sur ce lien pour choisir un nouveau mot de passe (valable "
                        + expirationMinutes + " minutes) :\n" + lien + "\n\n"
                        + "Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail : "
                        + "votre mot de passe actuel reste inchangé.");
        if (!envoye) {
            log.error("Échec de l'envoi de l'e-mail de réinitialisation au compte {} ({})",
                    utilisateur.getLogin(), utilisateur.getEmail());
        }
    }

    @Override
    public void reinitialiser(String token, String nouveauMotDePasse) {
        TokenReinitialisationMotDePasse tokenEntite = tokenRepository.findByToken(Empreinte.de(token))
                .orElseThrow(() -> new RegleGestionException("Lien de réinitialisation invalide."));
        // 410 Gone (étape 7) : le lien a existé mais ne sert plus. Un nouveau lien s'obtient par
        // « Mot de passe oublié ».
        if (Boolean.TRUE.equals(tokenEntite.getUtilise())) {
            throw new LienExpireException("Ce lien a déjà été utilisé. Demandez-en un nouveau avec « Mot de passe oublié ».");
        }
        if (tokenEntite.getDateExpiration().isBefore(LocalDateTime.now())) {
            throw new LienExpireException("Ce lien a expiré. Demandez-en un nouveau avec « Mot de passe oublié ».");
        }

        Utilisateur utilisateur = tokenEntite.getUtilisateur();
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        if (extension != null) {
            extension.verifierMotDePasse(utilisateur, nouveauMotDePasse);
        }
        utilisateur.setMotDePasseHash(passwordEncoder.encode(nouveauMotDePasse));
        utilisateur.setMotDePasseAChanger(false);
        utilisateur.setCodeProvisoireExpireLe(null);
        utilisateur.setTentativesEchoueesConnexion(0);
        utilisateur.setVerrouilleJusqua(null);
        // Ferme aussi la page déjà ouverte ailleurs, sans attendre la fin de son jeton.
        utilisateur.setSessionId(null);
        utilisateurRepository.save(utilisateur);

        tokenEntite.setUtilise(Boolean.TRUE);
        tokenRepository.save(tokenEntite);

        // Toute session ouverte ailleurs (autre appareil) redevient invalide - cohérent avec un
        // changement de mot de passe volontaire.
        refreshTokenRepository.deleteByUtilisateurId(utilisateur.getId());
    }

    @Override
    public String creerLienActivation(Utilisateur utilisateur) {
        String token = nouveauJeton(utilisateur,
                LocalDateTime.now().plusHours(activationExpirationHeures));
        return frontendUrl + "/#/authentication/reset?token=" + token + "&activation=1";
    }

    private String nouveauJeton(Utilisateur utilisateur, LocalDateTime expiration) {
        String jeton = UUID.randomUUID().toString();
        TokenReinitialisationMotDePasse token = TokenReinitialisationMotDePasse.builder()
                .utilisateur(utilisateur)
                .token(Empreinte.de(jeton))
                .dateExpiration(expiration)
                .utilise(Boolean.FALSE)
                .dateCreation(LocalDateTime.now())
                .build();
        token.setEtablissementId(utilisateur.getEtablissementId());
        tokenRepository.save(token);
        return jeton;
    }
}
