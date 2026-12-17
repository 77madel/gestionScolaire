package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.CompteGenere;
import com.gestionscolaire.service.EnseignantService;
import com.gestionscolaire.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EnseignantServiceImpl implements EnseignantService {

    private final EnseignantRepository enseignantRepository;
    private final UtilisateurService utilisateurService;
    private final SecurityService securityService;

    @Override
    public Enseignant create(Enseignant enseignant) {
        if (enseignant.getMatriculeEnseignant() == null || enseignant.getMatriculeEnseignant().isBlank()) {
            enseignant.setMatriculeEnseignant(genererMatricule());
        }
        return enseignantRepository.save(enseignant);
    }

    @Override
    public Enseignant creerAvecCompte(Enseignant enseignant) {
        if (enseignant.getMatriculeEnseignant() == null || enseignant.getMatriculeEnseignant().isBlank()) {
            enseignant.setMatriculeEnseignant(genererMatricule());
        }

        String login = utilisateurService.genererLoginUnique(enseignant.getPrenom(), enseignant.getNom());
        Utilisateur compte = Utilisateur.builder()
                .nom(enseignant.getNom())
                .prenom(enseignant.getPrenom())
                .login(login)
                .email(enseignant.getEmail())
                .telephone(enseignant.getTelephone())
                .role(Role.ENSEIGNANT)
                .build();
        // Génère le mot de passe et marque le compte comme devant en changer à la première
        // connexion, mais n'envoie PAS encore l'e-mail - cf. UtilisateurServiceImpl.genererCompteSansEnvoi.
        // L'e-mail n'est envoyé qu'une fois le save() de la fiche enseignant ci-dessous réussi :
        // sinon un échec ici (ex. matricule dupliqué) annule le compte déjà créé alors que
        // l'enseignant a déjà reçu des identifiants pour un compte qui, finalement, n'existe pas.
        CompteGenere compteGenere = utilisateurService.genererCompteSansEnvoi(compte);

        enseignant.setUtilisateur(compteGenere.utilisateur());
        Enseignant enregistre = enseignantRepository.saveAndFlush(enseignant);
        utilisateurService.envoyerIdentifiants(compteGenere.utilisateur(), compteGenere.motDePasseClair());
        return enregistre;
    }

    @Override
    public String genererMatricule() {
        String annee = String.valueOf(Year.now().getValue());
        long sequence;
        String candidat;
        do {
            sequence = enseignantRepository.count() + 1;
            candidat = "ENS-" + annee + "-" + String.format("%03d", sequence);
        } while (enseignantRepository.existsByMatriculeEnseignant(candidat));
        return candidat;
    }

    @Override
    public Enseignant update(UUID id, Enseignant enseignant) {
        Enseignant existant = findById(id);
        enseignant.setId(id);
        // Le formulaire de modification n'expose pas le compte lié (créé uniquement à la création,
        // cf. creerAvecCompte) : sans ça, chaque modification du profil l'aurait silencieusement
        // délié en écrasant utilisateur_id avec null.
        if (enseignant.getUtilisateur() == null) {
            enseignant.setUtilisateur(existant.getUtilisateur());
        }
        return enseignantRepository.save(enseignant);
    }

    @Override
    @Transactional(readOnly = true)
    public Enseignant findById(UUID id) {
        Enseignant enseignant = enseignantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
        securityService.verifierMemeEtablissement(enseignant.getEtablissementId());
        return enseignant;
    }

    @Override
    @Transactional(readOnly = true)
    public Enseignant findByMatricule(String matricule) {
        return enseignantRepository.findByMatriculeEnseignant(matricule)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun enseignant avec le matricule " + matricule));
    }

    @Override
    @Transactional(readOnly = true)
    public Enseignant findByUtilisateurId(UUID utilisateurId) {
        return enseignantRepository.findByUtilisateurId(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun enseignant lié à cet utilisateur."));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Enseignant> findAll() {
        return enseignantRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Enseignant> rechercherParNom(String motCle) {
        return enseignantRepository.rechercherParNom(TenantContext.get(), motCle);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Enseignant> rechercherParNom(String motCle, Pageable pageable) {
        return enseignantRepository.rechercherParNom(TenantContext.get(), motCle, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Enseignant> findAll(Pageable pageable) {
        return enseignantRepository.findByEtablissementId(TenantContext.get(), pageable);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        enseignantRepository.deleteById(id);
    }
}
