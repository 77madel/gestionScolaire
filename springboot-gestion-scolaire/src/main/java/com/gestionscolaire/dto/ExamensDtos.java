package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.ResultatExamen;
import com.gestionscolaire.model.enums.StatutDossierExamen;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Examens nationaux, examens blancs et compositions des écoles. */
public final class ExamensDtos {

    private ExamensDtos() {
    }

    /** examen : la classe est la dernière avant cet examen national. */
    public record ClasseExamenDto(UUID id, String nom, UUID niveauId, String niveau, UUID filiereId, String filiere, TypeSessionExamen examen) {
    }

    /** Ce qu'on peut ouvrir, avec les classes de l'année. */
    public record ChoixSessionDto(List<TypeSessionExamen> types, List<ClasseExamenDto> classes, List<EnseignantExamenDto> enseignants) {
    }

    public record EnseignantExamenDto(UUID id, String nom) {
    }

    public record SessionDto(UUID id, TypeSessionExamen type, String libelle, LocalDate dateDebut, LocalDate dateFin, LocalDate dateLimiteDossiers, String centre, List<UUID> classes, long candidats,
                             LocalDateTime publieeLe, LocalDateTime anonymatLeveLe) {
    }

    public record SessionSaisieDto(@NotNull UUID anneeScolaireId, @NotNull TypeSessionExamen type, @NotBlank @Size(max = 100) String libelle, LocalDate dateDebut, LocalDate dateFin, LocalDate dateLimiteDossiers,
                                   @Size(max = 150) String centre, @NotEmpty(message = "Choisissez au moins une classe.") List<@NotNull UUID> classes) {
    }

    /** aComparer : l'identité est à comparer à l'acte de naissance. */
    public record CandidatDto(UUID id, UUID eleveId, String matricule, String matriculeOfficiel, String nom, String prenom, LocalDate dateNaissance, String lieuNaissance, String sexe, UUID classeId, String classe,
                              UUID filiereId, String filiere, String centre, String numeroPlace, StatutDossierExamen statut, List<String> anomalies, boolean aComparer, String remarque, LocalDate transmisLe,
                              ResultatExamen resultat, String mention) {
    }

    /** nouveaux : élèves admis dans ces classes et pas encore sur la liste. */
    public record CandidatsDto(SessionDto session, List<CandidatDto> candidats, int nouveaux) {
    }

    public record ActualisationDto(int ajoutes, int retires) {
    }

    /** Ce que l'école écrit sur un candidat. */
    public record CandidatSaisieDto(UUID filiereId, @Size(max = 150) String centre, @Size(max = 20) String numeroPlace, @Size(max = 255) String remarque) {
    }

    public record LotDto(@NotEmpty(message = "Choisissez au moins un candidat.") List<@NotNull UUID> candidats) {
    }

    /** malgreTout : envoyer aussi les dossiers qui ne sont pas complets. */
    public record TransmissionDto(@NotEmpty(message = "Choisissez au moins un candidat.") List<@NotNull UUID> candidats, @NotNull @PastOrPresent LocalDate le, boolean malgreTout) {
    }

    /** resultat vide : effacer ce qui est saisi. */
    public record ResultatSaisieDto(@NotNull UUID candidatId, ResultatExamen resultat, @Size(max = 30) String mention) {
    }

    public record ResultatsSaisieDto(@NotEmpty List<@NotNull @Valid ResultatSaisieDto> resultats) {
    }

    public record ColonneDto(@NotNull ChampExamen champ, @NotBlank @Size(max = 60) String titre, @Size(max = 100) String texte) {
    }

    public record ModeleExamenDto(@NotBlank @Size(max = 200) String titre, @NotNull List<@NotNull TypePieceJustificative> pieces, boolean photo, boolean parents, boolean matriculeOfficiel,
                                  @NotEmpty(message = "Gardez au moins une colonne.") @Size(max = 25) List<@NotNull @Valid ColonneDto> colonnes) {
    }

    /** Ce qu'une colonne de la liste peut contenir. */
    public enum ChampExamen {
        NUMERO, NOM, PRENOM, NOM_COMPLET, SEXE, DATE_NAISSANCE, LIEU_NAISSANCE, NATIONALITE, NINA, MATRICULE, MATRICULE_OFFICIEL, NOM_PERE, NOM_MERE, COMMUNE, ECOLE, CLASSE, SERIE, CENTRE, NUMERO_PLACE,
        /** Le même texte à chaque ligne, vide pour une colonne à remplir à la main. */
        TEXTE
    }

    // --- Épreuves ---

    public record SurveillantDto(@NotNull UUID salleId, @NotNull UUID enseignantId, String nom) {
    }

    public record SalleEpreuveDto(UUID salleId, String salle, int candidats, List<SurveillantDto> surveillants) {
    }

    public record EpreuveDto(UUID id, UUID matiereId, String matiere, UUID niveauId, UUID filiereId, String pour, LocalDate jour, LocalTime heureDebut, LocalTime heureFin, BigDecimal coefficient, BigDecimal bareme,
                             UUID correcteurId, String correcteur, int candidats, int notes, LocalDateTime notesRenduesLe, List<SalleEpreuveDto> salles) {
    }

    public record EpreuveSaisieDto(@NotNull UUID matiereId, UUID niveauId, UUID filiereId, @NotNull LocalDate jour, @NotNull LocalTime heureDebut, @NotNull LocalTime heureFin,
                                   @NotNull @DecimalMin("0.5") @DecimalMax("99") BigDecimal coefficient, @NotNull @DecimalMin("1") @DecimalMax("100") BigDecimal bareme, UUID correcteurId) {
    }

    /** conflits : à régler avant d'annoncer le programme. manques : ce qui n'est pas encore fait. */
    public record ProgrammeDto(SessionDto session, List<EpreuveDto> epreuves, int places, int candidats, List<String> conflits, List<String> manques) {
    }

    public record PlageDto(@NotNull LocalTime debut, @NotNull LocalTime fin) {
    }

    /** Heures d'épreuve d'une journée ; samedi compris, dimanche et jours fériés sautés. */
    public record ProgrammeAutoDto(@NotNull LocalDate premierJour, @NotEmpty @Size(max = 4) List<@NotNull @Valid PlageDto> plages) {
    }

    public record PlacementDto(@NotEmpty(message = "Choisissez au moins une salle.") List<@NotNull UUID> salles, boolean melanger) {
    }

    public record SurveillantsSaisieDto(@NotNull List<@NotNull @Valid SurveillantDto> surveillants) {
    }

    public record SurveillantsAutoDto(@Min(1) @Max(4) int parSalle) {
    }

    // --- Notes sur copies anonymes ---

    public record CopieDto(@NotBlank String code, BigDecimal valeur, boolean absent) {
    }

    public record CopiesDto(UUID epreuveId, String session, String matiere, BigDecimal bareme, LocalDateTime rendueLe, List<CopieDto> copies) {
    }

    public record CopiesSaisieDto(@NotEmpty List<@NotNull @Valid CopieDto> copies) {
    }

    /** Ce qui attend un enseignant : les salles à surveiller et les copies à corriger. */
    public record MesExamensDto(List<MaSurveillanceDto> surveillances, List<MaCorrectionDto> corrections) {
    }

    public record MaSurveillanceDto(String session, String matiere, LocalDate jour, LocalTime heureDebut, LocalTime heureFin, String salle) {
    }

    public record MaCorrectionDto(UUID epreuveId, String session, String matiere, LocalDate jour, int copies, int notees, LocalDateTime rendueLe) {
    }

    public record StatMatiereDto(UUID epreuveId, String matiere, String pour, BigDecimal bareme, int presents, int absents, BigDecimal moyenne, BigDecimal min, BigDecimal max, BigDecimal reussite) {
    }

    /** moyenne vide : une épreuve manquée ou pas encore notée. notes : dans l'ordre des épreuves, « abs » pour un absent, vide si rien. */
    public record LigneResultatDto(UUID eleveId, String matricule, String eleve, String classe, List<String> notes, BigDecimal moyenne, Integer rang) {
    }

    /** Notes sur 20. reussite : part des candidats classés qui ont la moyenne, en pour cent. */
    public record ResultatsBlancDto(boolean anonymatLeve, int notesAttendues, int notesSaisies, List<StatMatiereDto> matieres, List<LigneResultatDto> candidats, BigDecimal moyenne, BigDecimal reussite) {
    }

    // --- Familles ---

    public record EpreuveFamilleDto(String matiere, LocalDate jour, LocalTime heureDebut, LocalTime heureFin, String note) {
    }

    public record ExamenFamilleDto(TypeSessionExamen type, String libelle, LocalDate dateDebut, LocalDate dateFin, String centre, String numeroPlace, String salle, Integer place, List<EpreuveFamilleDto> epreuves,
                                   ResultatExamen resultat, String mention, BigDecimal moyenne, Integer rang) {
    }
}
