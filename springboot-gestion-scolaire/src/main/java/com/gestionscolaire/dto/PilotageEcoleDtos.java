package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.DestinataireEtat;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Tableau de la direction, statistiques, états pour l'administration et synthèse de la semaine. */
public final class PilotageEcoleDtos {

    private PilotageEcoleDtos() {
    }

    /** Ce qui attend un geste. lien : la page où le faire. */
    public record PointDto(String titre, String detail, String lien, long nombre) {
    }

    /** absences : justifiées ou non ; attendues : présences attendues aux appels faits. taux : vide sans aucun appel. */
    public record SemaineDto(LocalDate lundi, long absences, long attendues, Double taux) {
    }

    public record AppelManquantDto(LocalDate date, LocalTime debut, String classe, String matiere, String enseignant) {
    }

    public record NoteManquanteDto(String enseignant, String classe, String matiere, String manque) {
    }

    /** reussite : part des élèves qui ont la moyenne, vide sans bulletin. publies : bulletins déjà publiés, parmi ceux calculés. */
    public record ReussiteDto(String periode, long bulletins, long publies, Integer reussite) {
    }

    public record RecouvrementDto(int pourcentage, BigDecimal attendu, BigDecimal reste) {
    }

    public record ClasseTableauDto(UUID classeId, String classe, String niveau, long eleves, long filles, Integer places, Double absences, Integer reussite) {
    }

    /** Les chiffres d'argent sont vides pour qui n'a pas le droit de les voir. */
    public record TableauDirectionDto(String annee, long eleves, long filles, List<PointDto> points, List<SemaineDto> semaines, int appelsPrevus, List<AppelManquantDto> appelsManquants,
                                      String periodeNotes, LocalDate limiteNotes, List<NoteManquanteDto> notesManquantes, ReussiteDto reussite, RecouvrementDto recouvrement, List<ClasseTableauDto> classes) {
    }

    // --- Résultats ---

    /** repartition : élèves par dixième du barème, le dernier contient la note maximale. */
    public record ChiffresDto(int notes, BigDecimal moyenne, BigDecimal min, BigDecimal max, Integer reussite, List<Integer> repartition) {
    }

    public record MatiereResultatsDto(UUID matiereId, String matiere, String enseignant, ChiffresDto chiffres) {
    }

    /** generale : d'après les bulletins ; vide pour un enseignant qui n'est pas le professeur principal. */
    public record ClasseResultatsDto(UUID classeId, String classe, String niveau, int bareme, int eleves, ChiffresDto generale, int publies, List<MatiereResultatsDto> matieres) {
    }

    public record ResultatsPeriodeDto(UUID periodeId, String periode, String annee, List<ClasseResultatsDto> classes) {
    }

    // --- D'une année à l'autre ---

    /** interne : part des mêmes élèves qui avaient la moyenne à l'école cette année-là. */
    public record ExamenAnneeDto(String examen, long presentes, long admis, Integer taux, Integer interne) {
    }

    public record AnneeResultatsDto(UUID anneeId, String annee, boolean enCours, long eleves, long filles, Integer reussite, long passages, long redoublements, Integer tauxPassage, long abandons, List<ExamenAnneeDto> examens) {
    }

    // --- États pour l'administration ---

    public record NiveauEtatDto(String niveau, int classes, int garcons, int filles, int nouveauxGarcons, int nouvellesFilles, int redoublants, int redoublantes, int abandonsGarcons, int abandonsFilles) {
    }

    public record LigneAgeDto(String niveau, List<Integer> garcons, List<Integer> filles) {
    }

    public record AgesDto(List<Integer> ages, List<LigneAgeDto> niveaux) {
    }

    public record RepartitionDto(String libelle, int garcons, int filles) {
    }

    public record PersonnelEtatDto(String libelle, int hommes, int femmes, int nonPrecise) {
    }

    public record NombreDto(String libelle, int nombre) {
    }

    /** L'école à une date. anneeAge : l'âge compté est celui atteint au 31 décembre de cette année. aVerifier : à regarder avant d'envoyer. */
    public record EtatStatistiqueDto(String ecole, String annee, LocalDate au, int anneeAge, List<NiveauEtatDto> niveaux, AgesDto ages, List<RepartitionDto> statuts, List<RepartitionDto> departs,
                                     List<PersonnelEtatDto> personnel, List<NombreDto> diplomes, List<String> aVerifier) {
    }

    public record EtatDemandeDto(UUID id, DestinataireEtat destinataire, String objet, UUID anneeId, String annee, LocalDate dateSituation, LocalDate aRendreLe, String remarque, LocalDateTime transmisLe, String transmisPar) {
    }

    public record EtatDemandeSaisieDto(@NotNull DestinataireEtat destinataire, @Size(max = 150) String objet, @NotNull UUID anneeId, @NotNull LocalDate dateSituation, LocalDate aRendreLe) {
    }

    public record TransmissionDto(@Size(max = 500) String remarque) {
    }

    /** 1 : lundi, 7 : dimanche, 0 : jamais. */
    public record ReglagePilotageDto(@NotNull @Min(0) @Max(7) Integer jourSynthese) {
    }
}
