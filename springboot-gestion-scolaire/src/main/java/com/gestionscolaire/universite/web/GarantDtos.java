package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.LienGarant;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Échanges de l'espace du garant (EF-POR-03). */
public final class GarantDtos {

    private GarantDtos() {
    }

    /** Ce que l'étudiant accepte de montrer. */
    public record AccordDto(boolean resultats, boolean paiements, boolean absences) {
    }

    /** accord : celui que l'étudiant a donné par écrit ; sans effet tant qu'il est mineur. */
    public record GarantSaisieDto(@NotBlank @Size(max = 50) String matricule, @NotBlank @Size(max = 100) String nom, @NotBlank @Size(max = 100) String prenom, @NotNull LienGarant lien,
                                  @Size(max = 30) String telephone, @NotBlank @Email @Size(max = 150) String email, @NotNull AccordDto accord) {
    }

    /** majeurLe : dernier jour où le garant voit tout, ou null si l'étudiant est majeur. active : le garant a choisi son mot de passe. accordPar : null pour l'étudiant lui-même. */
    public record GarantDto(UUID id, UUID eleveId, String matricule, String etudiant, String garant, LienGarant lien, String telephone, String email, boolean active, LocalDate majeurLe,
                            AccordDto accord, LocalDateTime accordLe, String accordPar) {
    }

    /** Étudiant retrouvé par son matricule, avec le garant déjà connu de son dossier. */
    public record EtudiantGarantDto(String matricule, String etudiant, LocalDate majeurLe, String garantNom, LienGarant garantLien, String garantTelephone) {
    }

    /** Vu par l'étudiant. */
    public record MonGarantDto(UUID id, String garant, LienGarant lien, String telephone, LocalDate majeurLe, AccordDto accord) {
    }

    /** Vu par le garant : visible dit ce qu'il peut ouvrir. */
    public record EtudiantSuiviDto(UUID id, String matricule, String nom, String prenom, String formation, Integer niveau, String annee, AccordDto visible) {
    }

    public record ReglageGarantDto(@Min(15) @Max(25) int majorite) {
    }
}
