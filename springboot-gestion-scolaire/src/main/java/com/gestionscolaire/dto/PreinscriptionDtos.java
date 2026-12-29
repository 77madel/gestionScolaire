package com.gestionscolaire.dto;

import com.gestionscolaire.dto.DoublonDtos.RessemblanceDto;
import com.gestionscolaire.model.enums.*;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class PreinscriptionDtos {

    private PreinscriptionDtos() {
    }

    // --- Page publique ---

    public record AccueilDto(String ecole, boolean ouverte, String message, List<NiveauPublicDto> niveaux, List<TypePieceJustificative> pieces) {
    }

    public record NiveauPublicDto(UUID id, String libelle) {
    }

    /** accordDonnees : sans lui, l'école ne peut rien enregistrer. */
    public record DemandeDto(@NotBlank @Size(max = 100) String nom, @NotBlank @Size(max = 100) String prenom, @NotNull LocalDate dateNaissance, boolean naissanceApproximative,
                             @Size(max = 100) String lieuNaissance, @NotNull Sexe sexe, @Size(max = 60) String nationalite, @Size(max = 200) String nomPere, @Size(max = 200) String nomMere,
                             @Size(max = 255) String adresse, @Size(max = 100) String commune, @NotNull UUID niveauId, @Size(max = 150) String etablissementOrigine,
                             @NotBlank @Size(max = 100) String tuteurNom, @NotBlank @Size(max = 100) String tuteurPrenom, @NotBlank @Size(max = 50) String tuteurLien,
                             @NotBlank @Size(max = 20) String tuteurTelephone, @Size(max = 20) String tuteurWhatsapp, @Email @Size(max = 150) String tuteurEmail,
                             @NotBlank @Size(max = 30) String tuteurLangue,
                             @AssertTrue(message = "L'accord sur l'usage des données est nécessaire pour déposer la demande.") boolean accordDonnees, boolean accordPhoto) {
    }

    /** Le code n'est montré qu'une fois. */
    public record AccesDto(String numero, String code) {
    }

    public record SuiviDto(String numero, String nom, String prenom, String niveau, StatutPreinscription statut, String motif, LocalDateTime deposeeLe,
                           List<TypePieceJustificative> piecesDeposees) {
    }

    // --- Secrétariat ---

    public record PieceDto(UUID id, TypePieceJustificative type, String nomFichier) {
    }

    public record PreinscriptionDto(UUID id, String numero, String nom, String prenom, LocalDate dateNaissance, boolean naissanceApproximative, String lieuNaissance, Sexe sexe,
                                    String nationalite, String nomPere, String nomMere, String adresse, String commune, UUID niveauId, String niveau, String etablissementOrigine,
                                    String tuteurNom, String tuteurPrenom, String tuteurLien, String tuteurTelephone, String tuteurWhatsapp, String tuteurEmail, String tuteurLangue,
                                    boolean accordPhoto, StatutPreinscription statut, String motif, LocalDateTime deposeeLe, UUID inscriptionId, List<PieceDto> pieces,
                                    List<RessemblanceDto> doublons) {
    }

    /** eleveId : élève déjà enregistré à qui rattacher la demande ; sinon un nouveau dossier est créé. */
    public record AcceptationDto(@NotNull UUID classeId, UUID eleveId) {
    }

    public record RefusDto(@NotBlank @Size(max = 255) String motif) {
    }
}
