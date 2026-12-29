package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypePieceJustificative;

import java.time.LocalDateTime;
import java.util.UUID;

public record PieceJustificativeDto(
        UUID id,
        UUID inscriptionId,
        TypePieceJustificative type,
        String nomFichierOriginal,
        LocalDateTime dateAjout,
        com.gestionscolaire.model.enums.StatutPiece statut,
        String motifRefus
) {}
