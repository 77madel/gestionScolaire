package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;

/** Login ou e-mail - cf. ReinitialisationMotDePasseService.demander. */
public record DemandeReinitialisationDto(
        @NotBlank String identifiant
) {}
