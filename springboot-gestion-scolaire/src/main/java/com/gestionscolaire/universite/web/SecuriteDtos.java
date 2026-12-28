package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Role;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Sécurité et journal d'une université échangés avec l'application. */
public final class SecuriteDtos {

    private SecuriteDtos() {
    }

    /** jurys : les membres d'un jury y sont soumis quel que soit leur rôle. */
    public record ReglageSecuriteDto(@NotNull List<@NotNull Role> roles, boolean jurys) {
    }

    /** Compte soumis à la double authentification. activeeLe : null tant qu'il n'a pas relié son téléphone. */
    public record CompteDoubleDto(UUID id, String nom, String login, Role role, LocalDateTime activeeLe, int codesSecours) {
    }

    /** date null : jamais faite. */
    public record ExecutionDto(LocalDateTime date, boolean reussie) {
    }

    public record SecuriteDto(ReglageSecuriteDto reglage, List<CompteDoubleDto> comptes, int administrateurs, ExecutionDto sauvegarde, boolean sauvegardeEnRetard, ExecutionDto essaiRestauration) {
    }

    /** moi : la session d'où vient la demande, que l'on ferme en se déconnectant. */
    public record SessionDto(UUID utilisateurId, String nom, String login, String role, LocalDateTime ouverteLe, String adresse, String appareil, boolean moi) {
    }

    public record LigneJournalDto(LocalDateTime date, String auteur, String login, String action, String objet, String avant, String apres, String adresse) {
    }

    public record JournalDto(List<LigneJournalDto> lignes, long total, int page, int pages) {
    }
}
