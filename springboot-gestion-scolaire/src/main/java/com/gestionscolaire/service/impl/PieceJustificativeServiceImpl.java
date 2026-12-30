package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.PieceJustificative;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.PieceJustificativeRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.PieceJustificativeService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PieceJustificativeServiceImpl implements PieceJustificativeService {

    private static final Set<String> TYPES_AUTORISES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final long TAILLE_MAX = 5 * 1024 * 1024; // 5 Mo

    private final PieceJustificativeRepository pieceJustificativeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final StorageService storageService;
    private final SecurityService securityService;

    @Override
    public PieceJustificative uploader(UUID inscriptionId, TypePieceJustificative type, MultipartFile fichier) {
        Inscription inscription = inscriptionRepository.findById(inscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Inscription", inscriptionId));
        securityService.verifierMemeEtablissement(inscription.getEtablissementId());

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
        String chemin = storageService.sauvegarder("pieces-justificatives", nomFichierStocke, contenu);

        PieceJustificative piece = PieceJustificative.builder()
                .inscription(inscription)
                .type(type)
                .nomFichierOriginal(com.gestionscolaire.fichier.DocumentRecu.nom(fichier))
                .cheminFichier(chemin)
                .dateAjout(LocalDateTime.now())
                .build();

        return pieceJustificativeRepository.save(piece);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PieceJustificative> findByInscription(UUID inscriptionId) {
        Inscription inscription = inscriptionRepository.findById(inscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Inscription", inscriptionId));
        securityService.verifierMemeEtablissement(inscription.getEtablissementId());
        return pieceJustificativeRepository.findByInscriptionIdOrderByDateAjoutDesc(inscriptionId);
    }

    @Override
    @Transactional(readOnly = true)
    public PieceJustificative findById(UUID id) {
        PieceJustificative piece = pieceJustificativeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pièce justificative", id));
        securityService.verifierMemeEtablissement(piece.getEtablissementId());
        return piece;
    }

    @Override
    public PieceJustificative controler(UUID id, com.gestionscolaire.model.enums.StatutPiece statut, String motif) {
        PieceJustificative piece = findById(id);
        boolean refus = statut == com.gestionscolaire.model.enums.StatutPiece.REFUSEE;
        if (refus && (motif == null || motif.isBlank() || motif.trim().length() > 255)) {
            throw new RegleGestionException("Indiquez pourquoi la pièce est refusée, en 255 caractères au plus.");
        }
        piece.setStatut(statut);
        piece.setMotifRefus(refus ? motif.trim() : null);
        return pieceJustificativeRepository.save(piece);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        pieceJustificativeRepository.deleteById(id);
    }
}
