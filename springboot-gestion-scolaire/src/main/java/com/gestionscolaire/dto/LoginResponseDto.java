package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Role;

import java.util.UUID;

public record LoginResponseDto(
        String token,
        String refreshToken,
        String type,
        UUID userId,
        String login,
        Role role
) {
    public static LoginResponseDto bearer(String token, String refreshToken, UUID userId, String login, Role role) {
        return new LoginResponseDto(token, refreshToken, "Bearer", userId, login, role);
    }
}
