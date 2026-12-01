package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutBulletin;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record BulletinDto(
        UUID id,
        UUID eleveId,
        UUID classeId,
        UUID periodeId,
        BigDecimal moyenneGenerale,
        Integer rang,
        BigDecimal tauxAssiduite,
        BigDecimal noteConduite,
        String appreciationGenerale,
        String decisionConseil,
        String decisionConseilFinale,
        StatutBulletin statut,
        Integer version,
        LocalDateTime dateGeneration,
        String fichierPdf
) {}
