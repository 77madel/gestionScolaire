package com.gestionscolaire.universite.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Avis des étudiants sur les enseignements échangés avec l'application. */
public final class EnqueteDtos {

    private EnqueteDtos() {
    }

    public record ReglageEnqueteDto(@NotEmpty @Size(max = 20) List<@NotBlank @Size(max = 200) String> questions, @Min(3) @Max(50) int minimum, boolean commentaires) {
    }

    public enum EtatEnquete {
        A_VENIR, OUVERTE, TERMINEE
    }

    /** formation : absente pour toutes ; semestre : 1 ou 2 de l'année, absent pour les deux. */
    public record EnqueteDto(UUID id, UUID anneeId, String titre, UUID formationId, String formation, Integer semestre, LocalDate debut, LocalDate fin, EtatEnquete etat,
                             int minimum, boolean commentaires, boolean supprimable) {
    }

    public record EnqueteSaisieDto(@NotNull UUID annee, @NotBlank @Size(max = 100) String titre, UUID formation, @Min(1) @Max(2) Integer semestre, @NotNull LocalDate debut,
                                   @NotNull LocalDate fin) {
    }

    public record FinEnqueteDto(@NotNull LocalDate fin) {
    }

    /** notes : nombre de réponses de 1 à 5. */
    public record ResultatQuestionDto(String question, List<Integer> notes, double moyenne) {
    }

    public record CommentaireDto(UUID id, String texte) {
    }

    /** questions et commentaires sont absents tant que l'enquête est ouverte, ou quand il n'y a pas assez de réponses. */
    public record ResultatCoursDto(String ecCode, String ecIntitule, UUID enseignantId, String enseignant, int reponses, int attendues, Double moyenne,
                                   List<ResultatQuestionDto> questions, List<CommentaireDto> commentaires) {
    }

    public record ResultatsDto(EnqueteDto enquete, List<ResultatCoursDto> cours) {
    }

    // --- Étudiant ---

    public record CoursAEvaluerDto(String ecCode, String ecIntitule, UUID enseignantId, String enseignant, boolean fait) {
    }

    public record MonEnqueteDto(UUID id, String titre, LocalDate fin, int minimum, boolean commentaires, List<String> questions, List<CoursAEvaluerDto> cours) {
    }

    /** notes : une par question, dans l'ordre. */
    public record AvisDto(@NotBlank @Size(max = 20) String ecCode, @NotNull UUID enseignant, @NotEmpty @Size(max = 20) List<@NotNull @Min(1) @Max(5) Integer> notes,
                          @Size(max = 1000) String commentaire) {
    }
}
