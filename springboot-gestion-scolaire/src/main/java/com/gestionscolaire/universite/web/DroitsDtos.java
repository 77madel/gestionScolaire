package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.universite.model.Droit;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Rôles, droits et droits temporaires d'une université échangés avec l'application. */
public final class DroitsDtos {

    private DroitsDtos() {
    }

    /** toutUniversite : sans effet pour un compte limité à une partie de l'université. suppose : droits ajoutés en même temps, sans lesquels celui-ci ne sert à rien. */
    public record DroitDto(Droit code, String libelle, List<Droit> suppose, boolean toutUniversite) {
    }

    public record ModuleDroitsDto(String nom, List<DroitDto> droits) {
    }

    /** nom : null pour le rôle de base ; id : null quand ce rôle de base a encore les droits par défaut. comptes : comptes actifs qui l'ont. */
    public record RoleDto(UUID id, Role base, String nom, List<Droit> droits, long comptes) {
    }

    /** id et nom null : règle le rôle de base. La base d'un rôle existant ne change pas. */
    public record RoleSaisieDto(UUID id, @NotNull Role base, @Size(max = 60, message = "Le nom du rôle a au plus 60 caractères.") String nom, @NotNull List<@NotNull Droit> droits) {
    }

    /** roleId : null quand le compte a les droits de son rôle de base ; unites et formations vides quand il voit toute l'université. */
    public record CompteDroitsDto(UUID id, String nom, String login, Role base, UUID roleId, List<UUID> unites, List<UUID> formations) {
    }

    public record AttributionDto(UUID roleId) {
    }

    /** Tout vide : le compte voit toute l'université. */
    public record PerimetreDto(@NotNull @Size(max = 200) Set<@NotNull UUID> unites, @NotNull @Size(max = 500) Set<@NotNull UUID> formations) {
    }

    /** enCours : false une fois la date passée ; le droit ne sert plus. */
    public record DroitTemporaireDto(UUID id, UUID utilisateurId, String nom, String droit, LocalDate jusquAu, String motif, boolean enCours) {
    }

    public record DroitTemporaireSaisieDto(@NotNull UUID utilisateurId, @NotNull Droit droit, @NotNull(message = "Indiquez le dernier jour.") LocalDate jusquAu,
                                           @NotBlank(message = "Indiquez le motif.") @Size(max = 200, message = "Le motif a au plus 200 caractères.") String motif) {
    }

    public record DroitsDto(List<ModuleDroitsDto> modules, List<RoleDto> roles, List<CompteDroitsDto> comptes, List<DroitTemporaireDto> temporaires) {
    }
}
