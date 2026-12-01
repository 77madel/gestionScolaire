package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.CanalNotification;
import com.gestionscolaire.model.enums.StatutRemise;
import com.gestionscolaire.model.enums.TypeNotification;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationDto(
        UUID id,
        UUID destinataireId,
        TypeNotification type,
        CanalNotification canal,
        String contenu,
        LocalDateTime dateEnvoi,
        StatutRemise statutRemise
) {}
