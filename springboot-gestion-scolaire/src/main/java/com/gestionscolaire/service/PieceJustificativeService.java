package com.gestionscolaire.service;

import com.gestionscolaire.model.PieceJustificative;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface PieceJustificativeService {

    /** Valide, stocke et rattache un document justificatif à une inscription. */
    /** Contrôle d'une pièce ; un refus demande un motif. */
    PieceJustificative controler(UUID id, com.gestionscolaire.model.enums.StatutPiece statut, String motif);

    PieceJustificative uploader(UUID inscriptionId, TypePieceJustificative type, MultipartFile fichier);

    List<PieceJustificative> findByInscription(UUID inscriptionId);

    PieceJustificative findById(UUID id);

    void deleteById(UUID id);
}
