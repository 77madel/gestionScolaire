package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypeInscription;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record InscriptionDto(
        UUID id,
        @NotNull UUID eleveId,
        @NotNull UUID classeId,
        UUID anneeScolaireId,
        @NotNull TypeInscription type,
        LocalDate dateInscription,
        StatutDossier statut,
        String piecesJustificatives,
        Boolean fraisPayes,
        String motifStatut
) {}
