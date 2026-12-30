package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Chapitre;
import com.gestionscolaire.model.Support;
import com.gestionscolaire.model.enums.TypeSupport;
import com.gestionscolaire.repository.ChapitreRepository;
import com.gestionscolaire.repository.SupportRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.SupportService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class SupportServiceImpl implements SupportService {

    private static final Map<TypeSupport, Set<String>> TYPES_AUTORISES = Map.of(
            TypeSupport.PDF, Set.of("application/pdf"),
            TypeSupport.DOCUMENT, Set.of("application/pdf", "application/msword",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            TypeSupport.EXERCICE, Set.of("application/pdf", "application/msword",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            TypeSupport.VIDEO, Set.of("video/mp4", "video/webm", "video/quicktime"));

    private final SupportRepository supportRepository;
    private final ChapitreRepository chapitreRepository;
    private final SecurityService securityService;
    private final StorageService storageService;

    @Override
    public Support ajouter(UUID chapitreId, String titre, TypeSupport type, Integer ordre, MultipartFile fichier, String url) {
        Chapitre chapitre = chapitreRepository.findById(chapitreId)
                .orElseThrow(() -> new ResourceNotFoundException("Chapitre", chapitreId));
        securityService.verifierProprietaireCours(chapitre.getCours().getEnseignant().getId());

        if (titre == null || titre.isBlank()) {
            throw new RegleGestionException("Le titre du support est obligatoire.");
        }

        String urlOuFichier;
        String nomFichierOriginal = null;
        if (type == TypeSupport.LIEN) {
            if (url == null || url.isBlank()) {
                throw new RegleGestionException("L'URL est obligatoire pour un support de type LIEN.");
            }
            // « javascript: » et autres adresses piégées ne passent pas.
            if (!url.strip().matches("(?i)https?://\\S+")) {
                throw new RegleGestionException("Le lien commence par http:// ou https://.");
            }
            urlOuFichier = url.strip();
        } else {
            if (fichier == null || fichier.isEmpty()) {
                throw new RegleGestionException("Aucun fichier reçu.");
            }
            String typeContenu = fichier.getContentType();
            Set<String> autorises = TYPES_AUTORISES.get(type);
            if (typeContenu == null || autorises == null || !autorises.contains(typeContenu.toLowerCase())) {
                throw new RegleGestionException("Format non supporté pour ce type de support.");
            }
            com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);
            byte[] contenu;
            try {
                contenu = fichier.getBytes();
            } catch (IOException e) {
                throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
            }
            String extension = extensionPour(typeContenu.toLowerCase());
            String nomFichierStocke = UUID.randomUUID() + extension;
            urlOuFichier = storageService.sauvegarder("supports-cours", nomFichierStocke, contenu);
            nomFichierOriginal = com.gestionscolaire.fichier.DocumentRecu.nom(fichier);
        }

        Support support = Support.builder()
                .chapitre(chapitre)
                .titre(titre)
                .type(type)
                .urlOuFichier(urlOuFichier)
                .nomFichierOriginal(nomFichierOriginal)
                .ordre(ordre != null ? ordre : 0)
                .dateAjout(LocalDateTime.now())
                .build();

        return supportRepository.save(support);
    }

    private String extensionPour(String typeContenu) {
        return switch (typeContenu) {
            case "application/pdf" -> ".pdf";
            case "application/msword" -> ".doc";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> ".docx";
            case "video/mp4" -> ".mp4";
            case "video/webm" -> ".webm";
            default -> ".mov";
        };
    }

    @Override
    @Transactional(readOnly = true)
    public List<Support> findByChapitre(UUID chapitreId) {
        return supportRepository.findByChapitreIdAndEtablissementIdOrderByOrdre(chapitreId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Support findById(UUID id) {
        Support support = supportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Support", id));
        securityService.verifierMemeEtablissement(support.getEtablissementId());
        return support;
    }

    @Override
    public Support renommer(UUID id, String titre, Integer ordre) {
        Support support = findById(id);
        securityService.verifierProprietaireCours(support.getChapitre().getCours().getEnseignant().getId());
        if (titre != null && !titre.isBlank()) {
            support.setTitre(titre);
        }
        if (ordre != null) {
            support.setOrdre(ordre);
        }
        return supportRepository.save(support);
    }

    @Override
    public void deleteById(UUID id) {
        Support support = findById(id);
        securityService.verifierProprietaireCours(support.getChapitre().getCours().getEnseignant().getId());
        supportRepository.deleteById(id);
    }
}
