package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutDemandeTransfert;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record DemandeTransfertEleveDto(
        UUID id,
        UUID eleveOrigineId,
        UUID etablissementOrigineId,
        UUID etablissementDestinationId,
        String nom,
        String prenom,
        LocalDate dateNaissance,
        String lieuNaissance,
        Sexe sexe,
        String motif,
        StatutDemandeTransfert statut,
        UUID proposeParId,
        LocalDateTime dateProposition,
        UUID traiteeParId,
        LocalDateTime dateTraitement,
        String commentaireReponse
) {}
