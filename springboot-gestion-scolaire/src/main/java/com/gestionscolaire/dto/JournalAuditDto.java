package com.gestionscolaire.dto;

import com.gestionscolaire.model.JournalAudit;

import java.time.LocalDateTime;
import java.util.UUID;

/** Lecture seule : le journal d'audit est alimenté par le système, pas par l'API. */
public record JournalAuditDto(
        UUID id,
        UUID utilisateurId,
        String utilisateurNom,
        String utilisateurPrenom,
        String action,
        String entiteConcernee,
        UUID idEntite,
        String ancienneValeur,
        String nouvelleValeur,
        LocalDateTime dateAction,
        UUID etablissementId
) {
    /** Suppose que j.getUtilisateur() (si non null) est déjà chargé - cf. open-in-view=false. */
    public static JournalAuditDto fromEntity(JournalAudit j) {
        return new JournalAuditDto(j.getId(), j.getUtilisateur() != null ? j.getUtilisateur().getId() : null,
                j.getUtilisateur() != null ? j.getUtilisateur().getNom() : null,
                j.getUtilisateur() != null ? j.getUtilisateur().getPrenom() : null,
                j.getAction(), j.getEntiteConcernee(), j.getIdEntite(), j.getAncienneValeur(),
                j.getNouvelleValeur(), j.getDateAction(), j.getEtablissementId());
    }
}
