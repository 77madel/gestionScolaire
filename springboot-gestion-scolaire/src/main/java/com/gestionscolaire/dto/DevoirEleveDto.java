package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutSoumission;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Espace élève "Devoirs" : un devoir de la classe de l'élève connecté, avec sa propre soumission
 * fusionnée dans le même objet (soumissionId == null si pas encore soumis) - /api/espace-eleve/devoirs.
 */
public record DevoirEleveDto(
        UUID id,
        String titre,
        String consignes,
        String matiere,
        String enseignantNomComplet,
        LocalDateTime dateCreation,
        LocalDateTime dateLimite,
        boolean aFichierConsigne,
        UUID soumissionId,
        LocalDateTime dateSoumission,
        String nomFichierReponse,
        StatutSoumission statut,
        BigDecimal note,
        String appreciation,
        boolean aFichierCorrige
) {}
