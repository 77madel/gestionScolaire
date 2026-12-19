package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EleveServiceImpl implements EleveService {

    private static final Set<String> TYPES_IMAGE_AUTORISES = Set.of("image/jpeg", "image/png");
    private static final long TAILLE_MAX_PHOTO = 3 * 1024 * 1024; // 3 Mo

    private final EleveRepository eleveRepository;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final EnseignantRepository enseignantRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EtablissementRepository etablissementRepository;

    @Override
    public Eleve create(Eleve eleve) {
        if (eleve.getMatricule() == null || eleve.getMatricule().isBlank()) {
            eleve.setMatricule(genererMatricule());
        }
        return eleveRepository.save(eleve);
    }

    @Override
    public Eleve update(UUID id, Eleve eleve) {
        findById(id);
        eleve.setId(id);
        return eleveRepository.save(eleve);
    }

    @Override
    @Transactional(readOnly = true)
    public Eleve findById(UUID id) {
        Eleve eleve = eleveRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Élève", id));
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        return eleve;
    }

    @Override
    @Transactional(readOnly = true)
    public Eleve findByMatricule(String matricule) {
        return eleveRepository.findByMatricule(matricule)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun élève avec le matricule " + matricule));
    }

    @Override
    @Transactional(readOnly = true)
    public Eleve findByUtilisateurId(UUID utilisateurId) {
        return eleveRepository.findByUtilisateurId(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun dossier élève n'est lié à ce compte."));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> findAll() {
        return eleveRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> findByStatutScolarite(StatutScolarite statut) {
        return eleveRepository.findByEtablissementIdAndStatutScolarite(TenantContext.get(), statut);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> rechercherParNom(String motCle) {
        return eleveRepository.rechercherParNom(TenantContext.get(), motCle);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> rechercherParNom(String motCle, Pageable pageable) {
        return eleveRepository.rechercherParNom(TenantContext.get(), motCle, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> findAll(Pageable pageable) {
        return eleveRepository.findByEtablissementId(TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> findByStatutScolarite(StatutScolarite statut, Pageable pageable) {
        return eleveRepository.findByEtablissementIdAndStatutScolarite(TenantContext.get(), statut, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Eleve> findByEnseignantConnecte(Pageable pageable) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        Utilisateur utilisateur = utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable."));
        Enseignant enseignant = enseignantRepository.findByUtilisateurId(utilisateur.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Aucun profil enseignant n'est lié à ce compte."));
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Établissement introuvable."));
        if (etablissement.getAnneeScolaireActive() == null) {
            return Page.empty(pageable);
        }
        return eleveRepository.findParEnseignantAffecte(
                enseignant.getId(), etablissement.getAnneeScolaireActive().getId(), TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> detecterDoublons(String nom, String prenom, LocalDate dateNaissance) {
        return eleveRepository.findByEtablissementIdAndNomIgnoreCaseAndPrenomIgnoreCaseAndDateNaissance(
                TenantContext.get(), nom, prenom, dateNaissance);
    }

    @Override
    public String genererMatricule() {
        String annee = String.valueOf(Year.now().getValue());
        long sequence;
        String candidat;
        do {
            sequence = eleveRepository.count() + 1;
            candidat = annee + "-" + String.format("%05d", sequence);
        } while (eleveRepository.existsByMatricule(candidat));
        return candidat;
    }

    @Override
    public Eleve uploaderPhoto(UUID id, MultipartFile fichier) {
        Eleve eleve = findById(id);

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX_PHOTO) {
            throw new RegleGestionException("La photo dépasse la taille maximale autorisée (3 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !TYPES_IMAGE_AUTORISES.contains(typeContenu.toLowerCase())) {
            throw new RegleGestionException("Format de photo non supporté (JPEG ou PNG uniquement).");
        }
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);

        String extension = "image/png".equals(typeContenu.toLowerCase()) ? ".png" : ".jpg";
        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Impossible de lire la photo envoyée", e);
        }

        String chemin = storageService.sauvegarder("photos", id + extension, contenu);
        eleve.setPhoto(chemin);
        return eleveRepository.save(eleve);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        eleveRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Eleve> findSupprimes() {
        return eleveRepository.findSupprimes(TenantContext.get());
    }

    @Override
    public Eleve restaurer(UUID id) {
        if (eleveRepository.restaurer(id, TenantContext.get()) == 0) {
            throw new ResourceNotFoundException("Élève", id);
        }
        return findById(id);
    }
}
