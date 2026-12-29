package com.gestionscolaire.dto;

import com.gestionscolaire.dto.DoublonDtos.RessemblanceDto;
import com.gestionscolaire.model.enums.*;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Vérification des inscriptions par la direction (INS-15) et réglages (INS-11). */
public final class DossierDtos {

    private DossierDtos() {
    }

    public record DossierDto(UUID id, UUID eleveId, String matricule, String nom, String prenom, Sexe sexe, LocalDate dateNaissance, boolean naissanceApproximative, boolean photo,
                             UUID classeId, String classe, long effectif, Integer capacite, String annee, TypeInscription type, OrigineInscription origine, String etablissementOrigine,
                             CanalSaisie canal, StatutDossier statut, String motif, LocalDateTime soumisLe, boolean enRetard, String saisiPar, LocalDate provisoireJusquAu,
                             int nombreRelances, LocalDate derniereRelanceLe, List<TypePieceJustificative> piecesManquantes, int piecesAControler, List<RessemblanceDto> doublons,
                             boolean fraisInscriptionPayes, boolean responsableConnu) {
    }

    public record CompteursDto(long aValider, long chezLeSecretariat, long provisoires, long provisoiresEchus, long preinscriptions) {
    }

    public record LotDto(@NotEmpty @Size(max = 100) List<@NotNull UUID> ids) {
    }

    /** ecartes : dossiers à regarder un par un, avec la raison. */
    public record ResultatLotDto(int valides, List<EcarteDto> ecartes) {
    }

    public record EcarteDto(UUID id, String eleve, String raison) {
    }

    public record PieceDemandeeDto(@NotNull TypePieceJustificative type, @NotNull CasPiece cas) {
    }

    /** adresse : fin de l'adresse publique de la préinscription. */
    public record ReglageInscriptionDto(@NotNull @Size(max = 6) List<@NotNull @jakarta.validation.Valid PieceDemandeeDto> pieces, boolean relancesActives,
                                        @Min(1) @Max(90) int premiereRelanceJours, @Min(1) @Max(90) int intervalleJours, @Min(1) @Max(10) int relancesMax,
                                        @Min(1) @Max(240) int rappelValidationHeures, @Min(7) @Max(365) int dureeProvisoireJours,
                                        boolean preinscriptionOuverte, @Size(max = 1000) String preinscriptionMessage, String adresse) {
    }
}
