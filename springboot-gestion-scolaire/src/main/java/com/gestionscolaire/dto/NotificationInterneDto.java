package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.TypeNotificationInterne;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationInterneDto(
        UUID id,
        TypeNotificationInterne type,
        String titre,
        String message,
        String lienCible,
        UUID referenceId,
        boolean lue,
        LocalDateTime dateCreation
) {}
