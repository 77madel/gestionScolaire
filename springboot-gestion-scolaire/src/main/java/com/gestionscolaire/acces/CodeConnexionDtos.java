package com.gestionscolaire.acces;

import com.gestionscolaire.dto.LoginResponseDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** Connexion d'un parent avec son téléphone. */
public final class CodeConnexionDtos {

    private CodeConnexionDtos() {
    }

    public record CodeParSmsDto(boolean actif) {
    }

    public record DemandeCodeDto(@NotBlank @Size(max = 30) String telephone) {
    }

    /** compte : null au premier envoi ; à préciser quand le numéro ouvre plusieurs comptes. */
    public record SaisieCodeDto(@NotBlank @Size(max = 30) String telephone, @NotBlank @Pattern(regexp = "\\d{6}", message = "Le code a six chiffres") String code, UUID compte) {
    }

    public record ChoixCompteDto(UUID compte, String nom, String ecole) {
    }

    /** session null : le code est bon, et il reste à choisir un compte. */
    public record ReponseCodeDto(LoginResponseDto session, List<ChoixCompteDto> choix) {
    }
}
