package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureSaisieDto;
import com.gestionscolaire.universite.web.ScolariteDto.PieceDeposeeDto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce que le public et les candidats voient : rien des autres dossiers ni du travail des agents. */
public final class CandidatureEnLigneDto {

    private CandidatureEnLigneDto() {
    }

    public record AdressePubliqueDto(String identifiant) {
    }

    public record AccueilDto(String universite, List<CampagnePubliqueDto> campagnes) {
    }

    public record CampagnePubliqueDto(UUID id, String formation, int niveau, String annee, LocalDate fin, List<String> pieces) {
    }

    public record OuvertureDto(@NotNull UUID campagneId, @NotBlank @Size(max = 100) String nom,
                               @NotBlank @Size(max = 100) String prenom, @NotBlank @Size(max = 30) String telephone,
                               @Email @Size(max = 150) String email) {
    }

    /** Le code n'est montré qu'ici : seule son empreinte est gardée. */
    public record AccesDto(String numero, String code) {
    }

    /** ouverte : la campagne accepte encore l'envoi du dossier. */
    public record DossierDto(String numero, StatutCandidature statut, String formation, int niveau, LocalDate fin, boolean ouverte,
                             CandidatureSaisieDto dossier, List<PieceDeposeeDto> pieces, List<String> manques, String motifDecision) {
    }
}
