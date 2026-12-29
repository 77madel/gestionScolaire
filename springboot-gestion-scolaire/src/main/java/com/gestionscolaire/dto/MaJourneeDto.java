package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.ModePaiement;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypePaiement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Travail de la personne connectée. encaisse : total de ses reçus du jour, sans ceux annulés. */
public record MaJourneeDto(LocalDate jour, long enAttente, long aReprendre, long valideesAujourdhui, List<LigneInscriptionDto> inscriptions,
                           BigDecimal encaisse, List<LigneRecuDto> recus) {

    public record LigneInscriptionDto(UUID id, String eleve, String classe, StatutDossier statut, String motif) {
    }

    public record LigneRecuDto(UUID id, UUID eleveId, String eleve, String numero, List<TypePaiement> frais, ModePaiement mode, BigDecimal montant, boolean annule) {
    }
}
