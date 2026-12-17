package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.GenerateurLogin;
import com.gestionscolaire.security.GenerateurMotDePasse;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class UtilisateurServiceImpl implements UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailGateway emailGateway;
    private final SecurityService securityService;

    @Override
    public Utilisateur create(Utilisateur utilisateur) {
        interdireRoleSuperAdmin(utilisateur.getRole());
        if (utilisateurRepository.existsByLogin(utilisateur.getLogin())) {
            throw new IllegalArgumentException("Ce login est déjà utilisé : " + utilisateur.getLogin());
        }
        return utilisateurRepository.save(utilisateur);
    }

    @Override
    public Utilisateur creerAvecMotDePasseGenere(Utilisateur utilisateur) {
        interdireRoleSuperAdmin(utilisateur.getRole());
        if (utilisateur.getEmail() == null || utilisateur.getEmail().isBlank()) {
            throw new RegleGestionException(
                    "Une adresse e-mail est obligatoire pour envoyer les identifiants de connexion.");
        }
        if (utilisateurRepository.existsByLogin(utilisateur.getLogin())) {
            throw new IllegalArgumentException("Ce login est déjà utilisé : " + utilisateur.getLogin());
        }

        String motDePasseGenere = GenerateurMotDePasse.generer();
        utilisateur.setMotDePasseHash(passwordEncoder.encode(motDePasseGenere));
        utilisateur.setMotDePasseAChanger(true);
        if (utilisateur.getDateCreation() == null) {
            utilisateur.setDateCreation(LocalDateTime.now());
        }
        if (utilisateur.getStatutActif() == null) {
            utilisateur.setStatutActif(Boolean.TRUE);
        }
        Utilisateur cree = utilisateurRepository.save(utilisateur);

        boolean envoye = emailGateway.envoyer(cree.getEmail(), "Vos identifiants de connexion",
                "Bonjour " + cree.getPrenom() + " " + cree.getNom() + ",\n\n"
                        + "Un compte vient d'être créé pour vous.\n\n"
                        + "Identifiant de connexion : " + cree.getLogin() + "\n"
                        + "Mot de passe provisoire : " + motDePasseGenere + "\n\n"
                        + "Pour des raisons de sécurité, vous devrez obligatoirement choisir un "
                        + "nouveau mot de passe dès votre première connexion.");
        if (!envoye) {
            log.error("Échec de l'envoi des identifiants par e-mail au compte {} ({})", cree.getLogin(), cree.getEmail());
        }

        return cree;
    }

    @Override
    @Transactional(readOnly = true)
    public String genererLoginUnique(String prenom, String nom) {
        return GenerateurLogin.genererUnique(prenom, nom, utilisateurRepository::existsByLogin);
    }

    @Override
    public Utilisateur update(UUID id, Utilisateur utilisateur) {
        interdireRoleSuperAdmin(utilisateur.getRole());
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
        utilisateur.setStatutActif(Boolean.FALSE);
        utilisateurRepository.save(utilisateur);
    }

    @Override
    public void activerCompte(UUID id) {
        Utilisateur utilisateur = findById(id);
        utilisateur.setStatutActif(Boolean.TRUE);
        utilisateurRepository.save(utilisateur);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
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
}
