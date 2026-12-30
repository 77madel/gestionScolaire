package com.gestionscolaire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Recherche d'un dossier qui existe peut-être déjà (INS-05). */
public final class DoublonDtos {

    private DoublonDtos() {
    }

    public record RechercheDto(UUID eleveId, @NotBlank @Size(max = 100) String nom, @NotBlank @Size(max = 100) String prenom, @NotNull LocalDate dateNaissance,
                               Boolean naissanceApproximative, @Size(max = 200) String nomPere, @Size(max = 200) String nomMere, @Size(max = 10) List<String> telephones) {
    }

    public record LotDto(@NotNull @Size(max = 1000) List<@NotNull @jakarta.validation.Valid RechercheDto> recherches) {
    }

    public record RessemblanceDto(UUID id, String matricule, String nom, String prenom, LocalDate dateNaissance, boolean naissanceApproximative,
                                  String nomPere, String nomMere, boolean photo, List<String> raisons) {
    }
}
