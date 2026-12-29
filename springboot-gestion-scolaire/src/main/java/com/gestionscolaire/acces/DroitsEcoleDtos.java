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

    /** modifie : la direction a changé les droits par défaut de ce rôle. */
    public record RoleDroitsDto(Role role, List<DroitEcole> droits, boolean modifie, long personnes) {
    }

    /** jusquAu null : sans fin. enCours : false quand ce jour est passé. */
    public record DroitPersonneDto(DroitEcole droit, String libelle, boolean ouvert, LocalDate jusquAu, String motif, String par, boolean enCours) {
    }

    /** droits : ce que la personne peut faire aujourd'hui, une fois tout compté. */
    public record PersonneDto(UUID id, String nom, String login, Role role, List<Role> rolesAjoutes, List<DroitPersonneDto> exceptions, List<DroitEcole> droits) {
    }

    public record DroitsEcoleDto(List<ModuleDto> modules, List<RoleDroitsDto> roles, List<PersonneDto> personnes) {
    }

    public record RoleSaisieDto(@NotNull List<@NotNull DroitEcole> droits) {
    }

    public record RolesAjoutesDto(@NotNull List<@NotNull Role> roles) {
    }

    public record DroitPersonneSaisieDto(@NotNull DroitEcole droit, boolean ouvert, LocalDate jusquAu, @NotBlank @Size(max = 300) String motif) {
    }
}
