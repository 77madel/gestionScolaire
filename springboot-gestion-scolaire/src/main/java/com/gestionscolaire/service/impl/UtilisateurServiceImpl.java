package com.gestionscolaire.service.impl;

import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.util.Telephone;
import com.gestionscolaire.security.CodeAcces;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.GenerateurLogin;
import com.gestionscolaire.security.GenerateurMotDePasse;
import com.gestionscolaire.security.RefreshTokenService;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.CompteGenere;
import com.gestionscolaire.service.ReinitialisationMotDePasseService;
import com.gestionscolaire.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class UtilisateurServiceImpl implements UtilisateurService {

    /** « XXXX-XXXX » : quarante bits, et le compte se bloque après cinq essais. */
    private static final int LONGUEUR_CODE_PROVISOIRE = 9;

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailGateway emailGateway;
    private final SecurityService securityService;
    private final RefreshTokenService refreshTokenService;
    private final ReinitialisationMotDePasseService reinitialisationMotDePasseService;
    private final EtablissementRepository etablissementRepository;
    private final ObjectProvider<ExtensionSecurite> extensionSecurite;

    private final SmsGateway smsGateway;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.securite.activation-expiration-heures:48}")
    private long activationExpirationHeures;

    @Override
    public Utilisateur create(Utilisateur utilisateur) {
        interdireRoleSuperAdmin(utilisateur.getRole());
        verifierRoleDeLEtablissement(utilisateur.getRole());
        if (utilisateurRepository.existsByLogin(utilisateur.getLogin())) {
            throw new IllegalArgumentException("Ce login est déjà utilisé : " + utilisateur.getLogin());
        }
        return utilisateurRepository.save(utilisateur);
    }

    @Override
    public Utilisateur creerAvecMotDePasseGenere(Utilisateur utilisateur) {
        CompteGenere compte = genererCompteSansEnvoi(utilisateur);
        envoyerIdentifiants(compte.utilisateur());
        return compte.utilisateur();
    }

    @Override
    public CompteGenere genererCompteSansEnvoi(Utilisateur utilisateur) {
        interdireRoleSuperAdmin(utilisateur.getRole());
        verifierRoleDeLEtablissement(utilisateur.getRole());
        utilisateur.setEmail(utilisateur.getEmail() == null || utilisateur.getEmail().isBlank() ? null : utilisateur.getEmail().trim());
        if (utilisateur.getEmail() == null) {
            exigerTelephone(utilisateur);
        }
        verifierFinAcces(utilisateur.getFinAcces());
        if (utilisateurRepository.existsByLogin(utilisateur.getLogin())) {
            throw new IllegalArgumentException("Ce login est déjà utilisé : " + utilisateur.getLogin());
        }
        if (utilisateur.getEmail() != null && utilisateurRepository.findByEmail(utilisateur.getEmail()).isPresent()) {
            throw new RegleGestionException("Cette adresse e-mail est déjà utilisée par un autre compte : " + utilisateur.getEmail());
        }

        // Mot de passe aléatoire que personne ne connaît : le titulaire choisit le sien par le lien
        // d'activation (étape 7). Le compte n'est donc jamais ouvert avec un mot de passe vide.
        String motDePasseGenere = GenerateurMotDePasse.generer();
        utilisateur.setMotDePasseHash(passwordEncoder.encode(motDePasseGenere));
        // Un parent sans e-mail n'a pas de mot de passe à choisir : il entre avec un code reçu par SMS.
        utilisateur.setMotDePasseAChanger(utilisateur.getEmail() != null || utilisateur.getRole() != Role.PARENT);
        if (utilisateur.getDateCreation() == null) {
            utilisateur.setDateCreation(LocalDateTime.now());
        }
        if (utilisateur.getStatutActif() == null) {
            utilisateur.setStatutActif(Boolean.TRUE);
        }
        // saveAndFlush (pas save) : force l'INSERT immédiatement, pour que toute violation de
        // contrainte (login/e-mail déjà utilisés par une requête concurrente, ou tout autre souci)
        // remonte ICI - avant l'envoi de l'e-mail, jamais après. Un save() simple aurait pu laisser
        // Hibernate différer l'INSERT jusqu'au commit, c'est-à-dire après le retour de cette
        // méthode : l'e-mail aurait alors été envoyé pour un compte qui, une fois la transaction
        // annulée par l'échec de l'INSERT, n'aurait jamais fini par exister.
        Utilisateur cree = utilisateurRepository.saveAndFlush(utilisateur);
        return new CompteGenere(cree);
    }

    @Override
    public void envoyerIdentifiants(Utilisateur utilisateur) {
        if (utilisateur.getEmail() == null) {
            envoyerParSms(utilisateur);
            return;
        }
        // Étape 7 : plus aucun mot de passe en clair par e-mail, seulement un lien à usage unique.
        String lien = reinitialisationMotDePasseService.creerLienActivation(utilisateur);
        boolean envoye = emailGateway.envoyer(utilisateur.getEmail(), "Activez votre compte",
                "Bonjour " + utilisateur.getPrenom() + " " + utilisateur.getNom() + ",\n\n"
                        + "Un compte vient d'être créé pour vous.\n\n"
                        + "Identifiant de connexion : " + utilisateur.getLogin() + "\n\n"
                        + "Cliquez sur ce lien pour choisir votre mot de passe (valable "
                        + activationExpirationHeures + " heures, une seule fois) :\n" + lien + "\n\n"
                        + "Si le lien a expiré, utilisez « Mot de passe oublié » sur la page de connexion.");
        if (!envoye) {
            log.error("Échec de l'envoi des identifiants par e-mail au compte {} ({})", utilisateur.getLogin(), utilisateur.getEmail());
        }
    }

    /** Un parent se connecte avec son numéro ; les autres reçoivent un code provisoire à changer dès la première connexion. */
    private void envoyerParSms(Utilisateur utilisateur) {
        String message = "DoniSo : votre espace parent est ouvert. Connectez-vous avec votre numero de telephone sur " + frontendUrl;
        if (utilisateur.getRole() != Role.PARENT) {
            String code = CodeAcces.tirerCode().substring(0, LONGUEUR_CODE_PROVISOIRE);
            utilisateur.setMotDePasseHash(passwordEncoder.encode(code));
            utilisateur.setMotDePasseAChanger(true);
            utilisateur.setCodeProvisoireExpireLe(LocalDateTime.now().plusHours(activationExpirationHeures));
            utilisateurRepository.saveAndFlush(utilisateur);
            message = "DoniSo : votre compte est ouvert. Identifiant : " + utilisateur.getLogin() + " Code provisoire : " + code + " (valable " + activationExpirationHeures + " h). " + frontendUrl;
        }
        if (!smsGateway.envoyer(Telephone.international(utilisateur.getTelephone()), message)) {
            log.error("Échec de l'envoi des identifiants par SMS au compte {}", utilisateur.getLogin());
        }
    }

    private void exigerTelephone(Utilisateur utilisateur) {
        if (!telephoneSuffit(utilisateur.getTelephone())) {
            throw new RegleGestionException(ecole() ? "Donnez une adresse e-mail ou un numéro de téléphone : les identifiants de connexion y sont envoyés."
                    : "Une adresse e-mail est obligatoire pour envoyer les identifiants de connexion.");
        }
        if (utilisateur.getRole() != Role.PARENT && !smsGateway.estConfiguree()) {
            throw new RegleGestionException("L'envoi de SMS n'est pas encore activé : donnez une adresse e-mail pour envoyer les identifiants de connexion.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean telephoneSuffit(String telephone) {
        return telephone != null && telephone.replaceAll("\\D", "").length() >= Telephone.CHIFFRES && ecole();
    }

    private boolean ecole() {
        return etablissementRepository.findById(TenantContext.get()).map(e -> !e.getProfil().moduleActif(Module.LMD)).orElse(false);
    }

    @Override
    public void verifierFinAcces(LocalDate finAcces) {
        if (finAcces != null && finAcces.isBefore(LocalDate.now())) {
            throw new RegleGestionException("Le dernier jour d'accès ne peut pas être déjà passé : pour fermer un compte tout de suite, désactivez-le.");
        }
    }

    @Override
    public Utilisateur renvoyerIdentifiants(UUID id) {
        Utilisateur utilisateur = findById(id);
        if (utilisateur.getEmail() != null && !utilisateur.isMotDePasseAChanger()) {
            throw new RegleGestionException("Cette personne a déjà choisi son mot de passe. Si elle l'a oublié, elle clique sur « Mot de passe oublié ».");
        }
        if (!utilisateur.accesOuvert()) {
            throw new RegleGestionException("Ce compte est désactivé : activez-le d'abord.");
        }
        if (utilisateur.getEmail() == null) {
            exigerTelephone(utilisateur);
            // Le code remplace le mot de passe : la page déjà ouverte ailleurs se ferme.
            utilisateur.setSessionId(null);
            refreshTokenService.revoquerTous(utilisateur);
        }
        envoyerIdentifiants(utilisateur);
        return utilisateur;
    }

    @Override
    @Transactional(readOnly = true)
    public String genererLoginUnique(String prenom, String nom) {
        return GenerateurLogin.genererUnique(prenom, nom, utilisateurRepository::existsByLogin);
    }

    @Override
    public Utilisateur update(UUID id, Utilisateur utilisateur) {
        interdireRoleSuperAdmin(utilisateur.getRole());
        verifierRoleDeLEtablissement(utilisateur.getRole());
        findById(id);
        utilisateur.setId(id);
        return utilisateurRepository.save(utilisateur);
    }

    @Override
    @Transactional(readOnly = true)
    public Utilisateur findById(UUID id) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
        interdireRoleSuperAdmin(utilisateur.getRole());
        securityService.verifierMemeEtablissement(utilisateur.getEtablissementId());
        return utilisateur;
    }

    @Override
    @Transactional(readOnly = true)
    public Utilisateur findByLogin(String login) {
        Utilisateur utilisateur = utilisateurRepository.findByLogin(login)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun utilisateur avec le login " + login));
        interdireRoleSuperAdmin(utilisateur.getRole());
        securityService.verifierMemeEtablissement(utilisateur.getEtablissementId());
        return utilisateur;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Utilisateur> findAll() {
        return utilisateurRepository.findByEtablissementIdAndRoleNot(TenantContext.get(), Role.SUPER_ADMIN);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Utilisateur> findByRole(Role role) {
        interdireRoleSuperAdmin(role);
        return utilisateurRepository.findByRoleAndEtablissementId(role, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Utilisateur> findByRole(Role role, Pageable pageable) {
        interdireRoleSuperAdmin(role);
        return utilisateurRepository.findByRoleAndEtablissementId(role, TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Utilisateur> findAll(Pageable pageable) {
        return utilisateurRepository.findByEtablissementIdAndRoleNot(TenantContext.get(), Role.SUPER_ADMIN, pageable);
    }

    @Override
    public void desactiverCompte(UUID id) {
        Utilisateur utilisateur = findById(id);
        avantPerteDAcces(utilisateur);
        utilisateur.setStatutActif(Boolean.FALSE);
        utilisateurRepository.save(utilisateur);
        // Sans ça, le compte désactivé pouvait continuer à renouveler indéfiniment son jeton
        // d'accès via /api/auth/refresh - cf. JwtAuthenticationFilter.compteDesactive.
        refreshTokenService.revoquerTous(utilisateur);
    }

    @Override
    public void activerCompte(UUID id) {
        Utilisateur utilisateur = findById(id);
        utilisateur.setStatutActif(Boolean.TRUE);
        // Un dernier jour déjà passé refermerait le compte aussitôt.
        if (utilisateur.getFinAcces() != null && utilisateur.getFinAcces().isBefore(LocalDate.now())) {
            utilisateur.setFinAcces(null);
        }
        utilisateurRepository.save(utilisateur);
    }

    @Override
    public void deleteById(UUID id) {
        avantPerteDAcces(findById(id));
        utilisateurRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Utilisateur> findSupprimes() {
        return utilisateurRepository.findSupprimes(TenantContext.get());
    }

    @Override
    public Utilisateur restaurer(UUID id) {
        if (utilisateurRepository.restaurer(id, TenantContext.get()) == 0) {
            throw new ResourceNotFoundException("Utilisateur", id);
        }
        return findById(id);
    }

    /**
     * SUPER_ADMIN est un role plateforme, pas un role d'etablissement - cf. docs/MULTI_ETABLISSEMENT.md.
     * Ce service, utilise par l'ecran d'administration des comptes d'un etablissement, ne doit
     * jamais creer, modifier, lister ni meme laisser deviner l'existence d'un tel compte.
     */
    private void interdireRoleSuperAdmin(Role role) {
        if (role == Role.SUPER_ADMIN) {
            throw new AccessDeniedException("Ce role ne peut pas etre gere depuis cet ecran.");
        }
    }

    private void avantPerteDAcces(Utilisateur utilisateur) {
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        if (extension != null) {
            extension.avantPerteDAcces(utilisateur);
        }
    }

    /** Bibliothécaire dans une université, surveillance et économe dans une école : ailleurs, ce compte n'ouvrirait rien. */
    private void verifierRoleDeLEtablissement(Role role) {
        if ((role == Role.SURVEILLANCE || role == Role.ECONOME) && !ecole()) {
            throw new RegleGestionException("Les rôles Surveillance générale et Économe n'existent que dans une école.");
        }
        if (role == Role.BIBLIOTHECAIRE && !etablissementRepository.findById(TenantContext.get())
                .map(e -> e.getProfil().moduleActif(Module.LMD)).orElse(false)) {
            throw new RegleGestionException("Le rôle Bibliothécaire n'existe que dans une université.");
        }
    }
}
