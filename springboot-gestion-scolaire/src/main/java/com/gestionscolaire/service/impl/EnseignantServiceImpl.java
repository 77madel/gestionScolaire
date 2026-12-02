package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EnseignantService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EnseignantServiceImpl implements EnseignantService {

    private final EnseignantRepository enseignantRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityService securityService;

    @Override
    public Enseignant create(Enseignant enseignant) {
        if (enseignant.getMatriculeEnseignant() == null || enseignant.getMatriculeEnseignant().isBlank()) {
            enseignant.setMatriculeEnseignant(genererMatricule());
        }
        return enseignantRepository.save(enseignant);
    }

    @Override
    public Enseignant creerAvecCompte(Enseignant enseignant, String login, String motDePasse) {
        if (utilisateurRepository.existsByLogin(login)) {
            throw new RegleGestionException("Ce login est déjà utilisé.");
        }
        if (enseignant.getMatriculeEnseignant() == null || enseignant.getMatriculeEnseignant().isBlank()) {
            enseignant.setMatriculeEnseignant(genererMatricule());
        }

        Utilisateur compte = Utilisateur.builder()
                .nom(enseignant.getNom())
                .prenom(enseignant.getPrenom())
                .login(login)
                .motDePasseHash(passwordEncoder.encode(motDePasse))
                .email(enseignant.getEmail())
                .telephone(enseignant.getTelephone())
                .role(Role.ENSEIGNANT)
                .statutActif(Boolean.TRUE)
                .dateCreation(LocalDateTime.now())
                .build();
        Utilisateur compteCree = utilisateurRepository.save(compte);

        enseignant.setUtilisateur(compteCree);
        return enseignantRepository.save(enseignant);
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
