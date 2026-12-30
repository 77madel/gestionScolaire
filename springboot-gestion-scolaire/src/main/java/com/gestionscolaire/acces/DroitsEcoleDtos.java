package com.gestionscolaire.acces;

import com.gestionscolaire.model.enums.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Droits d'une école échangés avec l'application. */
public final class DroitsEcoleDtos {

    private DroitsEcoleDtos() {
    }

    public record DroitDto(DroitEcole code, String libelle, Set<DroitEcole> suppose) {
    }

    public record ModuleDto(String nom, List<DroitDto> droits) {
    }

    /** id et nom null : rôle de base ; sinon rôle créé par la direction à partir de celui-là. modifie : elle a changé les droits par défaut du rôle de base. */
    public record RoleDroitsDto(UUID id, String nom, Role role, List<DroitEcole> droits, boolean modifie, long personnes) {
    }

    /** jusquAu null : sans fin. enCours : false quand ce jour est passé. */
    public record DroitPersonneDto(DroitEcole droit, String libelle, boolean ouvert, LocalDate jusquAu, String motif, String par, boolean enCours) {
    }

    /** roleCreeId : rôle créé qui remplace les droits de son type de compte ; rolesCreesAjoutes : ceux qui s'y ajoutent. droits : ce que la personne peut faire aujourd'hui, une fois tout compté. */
    public record PersonneDto(UUID id, String nom, String login, Role role, UUID roleCreeId, List<Role> rolesAjoutes, List<UUID> rolesCreesAjoutes, List<DroitPersonneDto> exceptions, List<DroitEcole> droits) {
    }

    public record DroitsEcoleDto(List<ModuleDto> modules, List<RoleDroitsDto> roles, List<PersonneDto> personnes) {
    }

    public record RoleSaisieDto(@NotNull List<@NotNull DroitEcole> droits) {
    }

    /** base : type de compte dont le rôle part ; il ne change plus ensuite. */
    public record RoleCreeSaisieDto(@NotBlank(message = "Donnez un nom à ce rôle.") @Size(max = 60, message = "Le nom du rôle a au plus 60 caractères.") String nom, @NotNull Role base,
                                    @NotNull List<@NotNull DroitEcole> droits) {
    }

    public record RolesAjoutesDto(@NotNull List<@NotNull Role> roles, List<@NotNull UUID> crees) {
    }

    public record DroitPersonneSaisieDto(@NotNull DroitEcole droit, boolean ouvert, LocalDate jusquAu, @NotBlank @Size(max = 300) String motif) {
    }
}
