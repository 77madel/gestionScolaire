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
        String motifStatut,
        com.gestionscolaire.model.enums.OrigineInscription origine,
        @jakarta.validation.constraints.Size(max = 150) String etablissementOrigine,
        /** À la création : IMPORT pour un import Excel ; toute autre valeur est ignorée. */
        com.gestionscolaire.model.enums.CanalSaisie canalSaisie,
        LocalDate provisoireJusquAu
) {}
