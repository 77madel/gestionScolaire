package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Devoir;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.repository.DevoirRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AnneeScolaireService;
import com.gestionscolaire.service.DevoirService;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DevoirServiceImpl implements DevoirService {

    private final DevoirRepository devoirRepository;
    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AnneeScolaireService anneeScolaireService;
    private final SecurityService securityService;
    private final StorageService storageService;
    private final NotificationInterneService notificationInterneService;

    @Override
    @Transactional(readOnly = true)
    public Devoir findById(UUID id) {
        Devoir devoir = devoirRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Devoir", id));
        securityService.verifierMemeEtablissement(devoir.getEtablissementId());
        return devoir;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Devoir> findByEnseignant(UUID enseignantId) {
        return devoirRepository.findByEnseignantIdAndEtablissementIdOrderByDateCreationDesc(enseignantId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Devoir> findPourEleveConnecte(UUID utilisateurId) {
        Eleve eleve = eleveRepository.findByUtilisateurId(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun dossier élève n'est lié à ce compte."));
        AnneeScolaire annee = anneeScolaireService.findActive();
        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), annee.getId())
                .orElseThrow(() -> new AccessDeniedException("Aucune inscription pour l'année scolaire active."));
        if (inscription.getStatut() != StatutDossier.VALIDE) {
            throw new AccessDeniedException("Votre inscription n'est pas validée pour l'année scolaire active.");
        }
        return devoirRepository.findByClasseIdAndAnneeScolaireIdOrderByDateCreationDesc(
                inscription.getClasse().getId(), annee.getId());
    }

    @Override
    public Devoir create(Devoir devoir, MultipartFile fichierConsigne) {
        securityService.verifierProprietaireDevoir(devoir.getEnseignant().getId());
        appliquerFichierConsigne(devoir, fichierConsigne);
        Devoir cree = devoirRepository.save(devoir);
        notificationInterneService.notifierNouveauDevoir(cree);
        return cree;
    }

    @Override
    public Devoir update(UUID id, Devoir devoir, MultipartFile fichierConsigne) {
        Devoir existant = findById(id);
        securityService.verifierProprietaireDevoir(existant.getEnseignant().getId());
        devoir.setId(id);
        devoir.setFichierConsigne(existant.getFichierConsigne());
        devoir.setNomFichierConsigne(existant.getNomFichierConsigne());
        appliquerFichierConsigne(devoir, fichierConsigne);
        return devoirRepository.save(devoir);
    }

    @Override
    public void deleteById(UUID id) {
        Devoir existant = findById(id);
        securityService.verifierProprietaireDevoir(existant.getEnseignant().getId());
        devoirRepository.deleteById(id);
    }

    private void appliquerFichierConsigne(Devoir devoir, MultipartFile fichierConsigne) {
        if (fichierConsigne == null || fichierConsigne.isEmpty()) {
            return;
        }
        byte[] contenu;
        try {
            contenu = fichierConsigne.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier de consignes", e);
        }
        String nomOriginal = fichierConsigne.getOriginalFilename();
        String extension = nomOriginal != null && nomOriginal.contains(".")
                ? nomOriginal.substring(nomOriginal.lastIndexOf('.'))
                : "";
        String nomFichierStocke = UUID.randomUUID() + extension;
        devoir.setFichierConsigne(storageService.sauvegarder("devoirs-consignes", nomFichierStocke, contenu));
        devoir.setNomFichierConsigne(nomOriginal);
    }
}
