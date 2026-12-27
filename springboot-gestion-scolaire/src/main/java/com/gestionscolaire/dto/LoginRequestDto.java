package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequestDto(
        @NotBlank String login,
        @NotBlank String motDePasse,
        /** Code de la double authentification ; absent quand le compte n'y est pas soumis. */
        String code
) {
    public LoginRequestDto(String login, String motDePasse) {
        this(login, motDePasse, null);
    }
}
