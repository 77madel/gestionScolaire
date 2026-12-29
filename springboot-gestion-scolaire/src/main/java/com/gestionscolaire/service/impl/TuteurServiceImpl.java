package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.CompteGenere;
import com.gestionscolaire.service.TuteurService;
import com.gestionscolaire.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class TuteurServiceImpl implements TuteurService {

    private final TuteurRepository tuteurRepository;
    private final EleveRepository eleveRepository;
    private final SecurityService securityService;
    private final UtilisateurService utilisateurService;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    public Tuteur create(Tuteur tuteur) {
        securityService.verifierMemeEtablissement(tuteur.getEleve().getEtablissementId());
        if (Boolean.TRUE.equals(tuteur.getTuteurPrincipal())) {
            demarquerAutresPrincipaux(tuteur.getEleve().getId(), null);
        }
        // L'e-mail d'identifiants n'est envoyé qu'une fois CE save() réussi (cf.
        // creerCompteParentSiEmailFourni) : sinon un échec ici (contrainte sur le Tuteur, par
        // exemple) annule le compte déjà créé alors que le parent a déjà reçu ses identifiants
        // pour un compte qui, finalement, n'existe pas.
        Optional<Utilisateur> parentConnu = compteDuParent(tuteur);
        CompteGenere compte = parentConnu.isPresent() ? null : creerCompteParentSiEmailFourni(tuteur);
        tuteur.setUtilisateur(compte != null ? compte.utilisateur() : parentConnu.orElse(null));
        Tuteur enregistre = tuteurRepository.saveAndFlush(tuteur);
        if (compte != null) {
            utilisateurService.envoyerIdentifiants(compte.utilisateur());
        }
        return enregistre;
    }

    @Override
    public Tuteur update(UUID id, Tuteur tuteur) {
        Tuteur existant = findById(id);
        // Vérifié aussi côté nouvel élève : le payload pourrait rattacher ce tuteur à un élève d'un
        // autre établissement, pas seulement conserver celui d'origine déjà validé par findById().
        securityService.verifierMemeEtablissement(tuteur.getEleve().getEtablissementId());
        tuteur.setId(id);
        if (Boolean.TRUE.equals(tuteur.getTuteurPrincipal())) {
            demarquerAutresPrincipaux(tuteur.getEleve().getId(), id);
        }
        // Le compte, une fois créé, n'est jamais délié ni recréé depuis cet écran. S'il n'existait
        // pas encore et qu'un e-mail vient d'être renseigné, on le crée maintenant - mais l'e-mail
        // d'identifiants n'est envoyé qu'une fois le save() du tuteur réussi (cf. create()).
        CompteGenere compte = null;
        if (existant.getUtilisateur() != null) {
            tuteur.setUtilisateur(existant.getUtilisateur());
        } else {
            Optional<Utilisateur> parentConnu = compteDuParent(tuteur);
            compte = parentConnu.isPresent() ? null : creerCompteParentSiEmailFourni(tuteur);
            tuteur.setUtilisateur(compte != null ? compte.utilisateur() : parentConnu.orElse(null));
        }
        Tuteur enregistre = tuteurRepository.saveAndFlush(tuteur);
        if (compte != null) {
            utilisateurService.envoyerIdentifiants(compte.utilisateur());
        }
        return enregistre;
    }

    /** Un parent de plusieurs enfants garde un seul compte : celui de l'école qui porte déjà son e-mail. */
    private Optional<Utilisateur> compteDuParent(Tuteur tuteur) {
        if (tuteur.getEmail() == null || tuteur.getEmail().isBlank()) {
            return Optional.empty();
        }
        return utilisateurRepository.findFirstByEmailIgnoreCaseAndRoleAndEtablissementIdAndStatutActifTrue(
                tuteur.getEmail().trim(), Role.PARENT, tuteur.getEleve().getEtablissementId());
    }

    /**
     * Compte de connexion (rôle PARENT) créé uniquement si un e-mail est fourni - c'est le seul
     * canal d'envoi du mot de passe généré, cf. UtilisateurServiceImpl.genererCompteSansEnvoi().
     * Identifiant généré automatiquement à partir du nom/prénom, jamais saisi manuellement.
     * L'e-mail d'identifiants n'est volontairement pas envoyé ici - cf. create()/update().
     */
    private CompteGenere creerCompteParentSiEmailFourni(Tuteur tuteur) {
        if (tuteur.getEmail() == null || tuteur.getEmail().isBlank()) {
            return null;
        }
        String login = utilisateurService.genererLoginUnique(tuteur.getPrenom(), tuteur.getNom());
        Utilisateur compte = Utilisateur.builder()
                .nom(tuteur.getNom())
                .prenom(tuteur.getPrenom())
                .login(login)
                .email(tuteur.getEmail())
                .telephone(tuteur.getTelephone())
                .role(Role.PARENT)
                .build();
        return utilisateurService.genererCompteSansEnvoi(compte);
    }

    /** Un seul tuteur principal par élève : on retire le drapeau des autres avant d'enregistrer le nouveau. */
    private void demarquerAutresPrincipaux(UUID eleveId, UUID idAConserver) {
        tuteurRepository.findByEleveId(eleveId).stream()
                .filter(t -> Boolean.TRUE.equals(t.getTuteurPrincipal()))
                .filter(t -> !t.getId().equals(idAConserver))
                .forEach(t -> {
                    t.setTuteurPrincipal(false);
                    tuteurRepository.save(t);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Tuteur findById(UUID id) {
        Tuteur tuteur = tuteurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tuteur", id));
        securityService.verifierMemeEtablissement(tuteur.getEtablissementId());
        return tuteur;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Tuteur> findByEleve(UUID eleveId) {
        verifierMemeEtablissementQueEleve(eleveId);
        return tuteurRepository.findByEleveId(eleveId);
    }

    @Override
    @Transactional(readOnly = true)
    public Tuteur findContactPrincipal(UUID eleveId) {
        verifierMemeEtablissementQueEleve(eleveId);
        return tuteurRepository.findByEleveIdAndTuteurPrincipalTrue(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun tuteur principal défini pour l'élève " + eleveId));
    }

    private void verifierMemeEtablissementQueEleve(UUID eleveId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", eleveId));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tuteur> rechercher(String q, Pageable pageable) {
        return tuteurRepository.rechercher(TenantContext.get(), q, pageable);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        tuteurRepository.deleteById(id);
    }
}
