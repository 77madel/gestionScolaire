package com.gestionscolaire.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record BulletinMatiereDto(
        UUID id,
        UUID bulletinId,
        UUID matiereId,
        BigDecimal moyenneMatiere,
        BigDecimal coefficient,
        String appreciationMatiere,
        String notesDetail
) {}
