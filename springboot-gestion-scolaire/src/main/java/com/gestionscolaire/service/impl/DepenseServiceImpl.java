package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.RepartitionCategorieDepenseDto;
import com.gestionscolaire.dto.StatistiqueDepenseDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Depense;
import com.gestionscolaire.repository.DepenseRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.DepenseService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DepenseServiceImpl implements DepenseService {

    private static final Set<String> TYPES_AUTORISES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final long TAILLE_MAX = 5 * 1024 * 1024; // 5 Mo

    private final DepenseRepository depenseRepository;
    private final StorageService storageService;
    private final SecurityService securityService;

    @Override
    public Depense create(Depense depense) {
        return depenseRepository.save(depense);
    }

    @Override
    public Depense update(UUID id, Depense depense) {
        Depense existante = findById(id);
        depense.setId(id);
        // Le justificatif n'est jamais fourni par ce formulaire (cf. uploaderJustificatif) : sans
        // ça, chaque modification l'aurait silencieusement délié en écrasant les colonnes avec null.
        depense.setCheminJustificatif(existante.getCheminJustificatif());
        depense.setNomFichierJustificatif(existante.getNomFichierJustificatif());
        return depenseRepository.save(depense);
    }

    @Override
    @Transactional(readOnly = true)
    public Depense findById(UUID id) {
        Depense depense = depenseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dépense", id));
        securityService.verifierMemeEtablissement(depense.getEtablissementId());
        return depense;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Depense> findByAnneeScolaire(UUID anneeScolaireId) {
        return depenseRepository.findByAnneeScolaireIdAndEtablissementIdOrderByDateDepenseDesc(anneeScolaireId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        depenseRepository.deleteById(id);
    }

    @Override
    public Depense uploaderJustificatif(UUID id, MultipartFile fichier) {
        Depense depense = findById(id);

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new RegleGestionException("Le fichier dépasse la taille maximale autorisée (5 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !TYPES_AUTORISES.contains(typeContenu.toLowerCase())) {
            throw new RegleGestionException("Format non supporté (PDF, JPEG ou PNG uniquement).");
        }
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);

        String extension = switch (typeContenu.toLowerCase()) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            default -> ".jpg";
        };

        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire le fichier envoyé", e);
        }

        String nomFichierStocke = UUID.randomUUID() + extension;
        String chemin = storageService.sauvegarder("depenses", nomFichierStocke, contenu);

        depense.setCheminJustificatif(chemin);
        depense.setNomFichierJustificatif(com.gestionscolaire.fichier.DocumentRecu.nom(fichier));
        return depenseRepository.save(depense);
    }

    @Override
    @Transactional(readOnly = true)
    public StatistiqueDepenseDto statistiques(UUID anneeScolaireId) {
        List<RepartitionCategorieDepenseDto> repartition = depenseRepository.sommerParCategorie(anneeScolaireId, TenantContext.get());
        BigDecimal total = repartition.stream().map(RepartitionCategorieDepenseDto::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new StatistiqueDepenseDto(anneeScolaireId, total, repartition);
    }
}
