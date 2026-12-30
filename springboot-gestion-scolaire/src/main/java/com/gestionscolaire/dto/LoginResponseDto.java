package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Role;

import java.util.UUID;

public record LoginResponseDto(
        String token,
        String refreshToken,
        String type,
        UUID userId,
        String login,
        Role role,
        /** Nom du rôle créé par la direction ; null quand le compte a un rôle connu de l'application. */
        String nomRole
) {
    public static LoginResponseDto bearer(String token, String refreshToken, UUID userId, String login, Role role, String nomRole) {
        return new LoginResponseDto(token, refreshToken, "Bearer", userId, login, role, nomRole);
    }
}
