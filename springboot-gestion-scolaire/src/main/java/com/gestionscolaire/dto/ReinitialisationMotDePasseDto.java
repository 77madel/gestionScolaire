package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReinitialisationMotDePasseDto(
        @NotBlank String token,
        @NotBlank @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères") String nouveauMotDePasse
) {}
