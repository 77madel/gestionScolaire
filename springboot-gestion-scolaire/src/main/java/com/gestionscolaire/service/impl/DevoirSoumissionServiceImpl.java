package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Devoir;
import com.gestionscolaire.model.DevoirSoumission;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutSoumission;
import com.gestionscolaire.repository.DevoirRepository;
import com.gestionscolaire.repository.DevoirSoumissionRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.DevoirSoumissionService;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DevoirSoumissionServiceImpl implements DevoirSoumissionService {

    private final DevoirSoumissionRepository devoirSoumissionRepository;
    private final DevoirRepository devoirRepository;
    private final EleveRepository eleveRepository;
    private final SecurityService securityService;
    private final StorageService storageService;
    private final NotificationInterneService notificationInterneService;

    @Override
    @Transactional(readOnly = true)
    public DevoirSoumission findById(UUID id) {
        DevoirSoumission soumission = devoirSoumissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Soumission", id));
        securityService.verifierMemeEtablissement(soumission.getEtablissementId());
        return soumission;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DevoirSoumission> findByDevoir(UUID devoirId) {
        Devoir devoir = devoirRepository.findById(devoirId)
                .orElseThrow(() -> new ResourceNotFoundException("Devoir", devoirId));
        securityService.verifierProprietaireDevoir(devoir.getEnseignant().getId());
        return devoirSoumissionRepository.findByDevoirIdOrderByDateSoumissionDesc(devoirId);
    }

    @Override
    public DevoirSoumission soumettre(UUID devoirId, UUID utilisateurId, MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new com.gestionscolaire.exception.RegleGestionException("Aucun fichier reçu.");
        }
        Devoir devoir = devoirRepository.findById(devoirId)
                .orElseThrow(() -> new ResourceNotFoundException("Devoir", devoirId));
        Eleve eleve = eleveRepository.findByUtilisateurId(utilisateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun dossier élève n'est lié à ce compte."));

        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }
        String nomOriginal = fichier.getOriginalFilename();
        String extension = nomOriginal != null && nomOriginal.contains(".")
                ? nomOriginal.substring(nomOriginal.lastIndexOf('.'))
                : "";
        String nomFichierStocke = UUID.randomUUID() + extension;
        String chemin = storageService.sauvegarder("devoirs-reponses", nomFichierStocke, contenu);

        DevoirSoumission soumission = devoirSoumissionRepository.findByDevoirIdAndEleveId(devoirId, eleve.getId())
                .orElseGet(() -> DevoirSoumission.builder().devoir(devoir).eleve(eleve).build());

        soumission.setFichierReponse(chemin);
        soumission.setNomFichierReponse(nomOriginal);
        soumission.setDateSoumission(LocalDateTime.now());
        // Une re-soumission (après correction) relance le cycle : l'ancienne correction n'est plus valable.
        soumission.setStatut(StatutSoumission.SOUMIS);
        soumission.setNote(null);
        soumission.setAppreciation(null);
        soumission.setFichierCorrige(null);
        soumission.setNomFichierCorrige(null);
        soumission.setDateCorrection(null);

        DevoirSoumission sauvegardee = devoirSoumissionRepository.save(soumission);
        notificationInterneService.notifierSoumissionDevoir(sauvegardee);
        return sauvegardee;
    }

    @Override
    public DevoirSoumission corriger(UUID soumissionId, BigDecimal note, String appreciation, MultipartFile fichierCorrige) {
        DevoirSoumission soumission = findById(soumissionId);
        securityService.verifierProprietaireDevoir(soumission.getDevoir().getEnseignant().getId());

        soumission.setNote(note);
        soumission.setAppreciation(appreciation);
        soumission.setStatut(StatutSoumission.CORRIGE);
        soumission.setDateCorrection(LocalDateTime.now());

        if (fichierCorrige != null && !fichierCorrige.isEmpty()) {
            byte[] contenu;
            try {
                contenu = fichierCorrige.getBytes();
            } catch (IOException e) {
                throw new UncheckedIOException("Impossible de lire le fichier corrigé", e);
            }
            String nomOriginal = fichierCorrige.getOriginalFilename();
            String extension = nomOriginal != null && nomOriginal.contains(".")
                    ? nomOriginal.substring(nomOriginal.lastIndexOf('.'))
                    : "";
            String nomFichierStocke = UUID.randomUUID() + extension;
            soumission.setFichierCorrige(storageService.sauvegarder("devoirs-corriges", nomFichierStocke, contenu));
            soumission.setNomFichierCorrige(nomOriginal);
        }

        DevoirSoumission sauvegardee = devoirSoumissionRepository.save(soumission);
        notificationInterneService.notifierCorrectionDevoir(sauvegardee);
        return sauvegardee;
    }
}
