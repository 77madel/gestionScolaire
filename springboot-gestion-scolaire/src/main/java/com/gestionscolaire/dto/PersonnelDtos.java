package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.MotifAbsencePersonnel;
import com.gestionscolaire.model.enums.StatutAbsencePersonnel;
import com.gestionscolaire.model.enums.StatutHeure;
import com.gestionscolaire.model.enums.TypeContrat;
import com.gestionscolaire.model.enums.TypePersonnel;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Contrats, pièces, heures et absences des enseignants. */
public final class PersonnelDtos {

    private PersonnelDtos() {
    }

    public record ContratDto(UUID id, TypeContrat type, LocalDate dateDebut, LocalDate dateFin, String nomFichier) {
    }

    public record PiecePersonnelDto(UUID id, String libelle, LocalDate expireLe, String nomFichier) {
    }

    public record DossierPersonnelDto(List<ContratDto> contrats, List<PiecePersonnelDto> pieces) {
    }

    public record ContratSaisiDto(@NotNull TypeContrat type, @NotNull LocalDate dateDebut, LocalDate dateFin) {
    }

    public record PieceSaisieDto(@NotBlank @Size(max = 100) String libelle, LocalDate expireLe) {
    }

    /** Contrat ou pièce qui arrive à sa fin. */
    public record EcheancePersonnelDto(UUID enseignantId, String enseignant, String quoi, LocalDate le) {
    }

    /** Heures d'un enseignant sur un mois. */
    public record MoisEnseignantDto(UUID enseignantId, String enseignant, TypePersonnel type, BigDecimal aValider, BigDecimal validees, BigDecimal contestees) {
    }

    public record HeureDto(UUID id, LocalDate date, LocalTime debut, LocalTime fin, BigDecimal duree, String cours, boolean remplacement, boolean ajoutee, StatutHeure statut, String motif) {
    }

    /** Cours prévu dont l'appel n'a pas été fait : son heure n'est pas comptée. */
    public record CoursSansAppelDto(LocalDate date, LocalTime debut, LocalTime fin, String cours) {
    }

    public record DetailHeuresDto(List<HeureDto> heures, List<CoursSansAppelDto> sansAppel) {
    }

    public record HeureSaisieDto(@NotNull UUID enseignantId, @NotNull @PastOrPresent LocalDate date, @NotNull LocalTime debut, @NotNull LocalTime fin, @NotBlank @Size(max = 255) String cours, @NotBlank @Size(max = 255) String motif) {
    }

    /** duree vide : celle du cours. */
    public record DecisionHeureDto(@NotNull StatutHeure statut, @DecimalMin("0.25") @DecimalMax("12") BigDecimal duree, @Size(max = 255) String motif) {
    }

    public record ContestationDto(@NotBlank @Size(max = 255) String motif) {
    }

    /** mois : 2027-03. */
    public record ValidationMoisDto(@NotNull @Pattern(regexp = "\\d{4}-\\d{2}") String mois, @NotEmpty(message = "Choisissez au moins un enseignant.") List<@NotNull UUID> enseignants) {
    }

    public record AbsencePersonnelDto(UUID id, UUID enseignantId, String enseignant, LocalDate dateDebut, LocalDate dateFin, MotifAbsencePersonnel motif, String detail, StatutAbsencePersonnel statut, String reponse) {
    }

    /** enseignantId vide : l'enseignant connecté. */
    public record AbsencePersonnelSaisieDto(UUID enseignantId, @NotNull LocalDate dateDebut, @NotNull LocalDate dateFin, @NotNull MotifAbsencePersonnel motif, @Size(max = 255) String detail) {
    }

    public record ReponseAbsenceDto(boolean accepter, @Size(max = 255) String reponse) {
    }
}
