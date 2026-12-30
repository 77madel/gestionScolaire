package com.gestionscolaire.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Effectifs, changements de classe, répartition et copie d'une année sur l'autre. */
public final class ClassesDtos {

    private ClassesDtos() {
    }

    public enum EtatEffectif { LIBRE, PRESQUE, COMPLETE }

    /** enAttente : dossiers pas encore admis pour cette classe ; quand elle est pleine, c'est sa liste d'attente. */
    public record EffectifDto(UUID classeId, int effectif, int filles, int maximum, int enAttente, EtatEffectif etat) {
    }

    /** depasser : la direction accepte d'aller au-delà du maximum (règle 6). */
    public record ChangementSaisieDto(@NotNull UUID classeId, @NotBlank @Size(max = 255) String motif, boolean depasser) {
    }

    public record ChangementDto(UUID id, String ancienne, String nouvelle, LocalDate dateEffet, String motif, String decidePar, LocalDateTime enregistreLe) {
    }

    public record DedoublementDto(@NotBlank @Size(max = 30) String nom, @NotNull @Min(1) @Max(200) Integer effectifMax, UUID salleId) {
    }

    // --- Répartition ---

    /** MINIMUM : le moins de changements possible. COMPLETE : tout le monde est réparti de nouveau. */
    public enum Etendue { MINIMUM, COMPLETE }

    public enum Fratries { ENSEMBLE, SEPAREES, INDIFFERENT }

    public record RepartitionEleveDto(UUID inscriptionId, UUID eleveId, String nom, String prenom, String matricule, boolean fille, boolean redoublant, BigDecimal moyenne, int fratrie, UUID classeActuelle, UUID classeProposee) {
    }

    public record RepartitionClasseDto(UUID classeId, String nom, int maximum) {
    }

    /** fratrie : même numéro pour les frères et sœurs, 0 pour un élève seul dans ce niveau. */
    public record RepartitionDto(List<RepartitionClasseDto> classes, List<RepartitionEleveDto> eleves, int changements) {
    }

    public record MouvementDto(@NotNull UUID inscriptionId, @NotNull UUID classeId) {
    }

    public record MouvementsDto(@NotEmpty List<@Valid MouvementDto> mouvements, boolean depasser) {
    }

    // --- Affectations ---

    public record MaitreUniqueDto(@NotNull UUID enseignantId, @NotEmpty List<@NotNull UUID> classeIds) {
    }

    /** dejaPrises : matières gardées par un autre enseignant. */
    public record MaitreUniqueResultatDto(int affectations, List<String> dejaPrises) {
    }

    public record RegroupementDto(@NotNull @Size(min = 2) List<@NotNull UUID> affectationIds) {
    }

    public record NouvelEnseignantDto(@NotNull UUID enseignantId) {
    }

    /** publie : l'emploi du temps suit déjà. Sinon un projet est à corriger. */
    public record ChangementEnseignantDto(boolean publie) {
    }

    // --- Copie d'une année ---

    public record StructureDto(int classes, int affectations, int tarifs, int disponibilites) {
    }

    public record CopieDto(@NotNull UUID sourceId, boolean affectations, boolean tarifs, boolean disponibilites) {
    }

    public record CopieResultatDto(StructureDto copie, List<String> avertissements) {
    }
}
