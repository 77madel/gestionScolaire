package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Accueil de l'enseignant d'une université. */
public final class AccueilEnseignantDtos {

    private AccueilEnseignantDtos() {
    }

    /**
     * seances : celles déjà commencées ; remplies : celles qui sont au cahier de textes ; sansAppel : celles, terminées, dont l'appel n'est pas fait.
     * presence : en % des heures appelées, absente sans appel. moyenne : des notes saisies, sur 20, sans les copies encore anonymes.
     */
    public record CoursAccueilDto(UUID anneeId, UUID ecId, String code, String intitule, String formation, int semestre, List<String> groupes, int etudiants,
                                  int minutesFaites, int minutesPrevues, int seances, int remplies, int sansAppel, Integer presence, BigDecimal moyenne,
                                  int notesSaisies, int notesAttendues, LocalDate limiteNotes, boolean notesEnRetard, int aCorriger) {
    }

    /** appel : fait, à faire maintenant ou null si ce n'est pas l'heure. */
    public record SeanceAccueilDto(SeanceDto seance, Boolean appel) {
    }

    /** etudiants : chacun compté une fois, même s'il suit plusieurs cours. prochaines : celles d'aujourd'hui, puis les suivantes. */
    public record AccueilEnseignantDto(String enseignant, String specialite, String annee, int groupes, int etudiants, int minutesSemaine, int seancesAujourdhui,
                                       List<SeanceAccueilDto> prochaines, List<CoursAccueilDto> cours) {
    }
}
