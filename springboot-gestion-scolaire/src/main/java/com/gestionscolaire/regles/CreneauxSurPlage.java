package com.gestionscolaire.regles;

import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.enums.JourSemaine;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Nombre de créneaux de cours réellement programmés sur une plage de dates : chaque créneau
 * hebdomadaire de l'emploi du temps compte une fois par semaine de la plage (son jour inclus).
 * Base du taux d'assiduité - auparavant le nombre de créneaux d'UNE semaine servait de
 * dénominateur pour tout un trimestre, si bien qu'une seule absence pouvait donner 0 %.
 */
public final class CreneauxSurPlage {

    private CreneauxSurPlage() {
    }

    public static long compter(List<CreneauEdt> creneauxHebdo, LocalDate debut, LocalDate fin) {
        if (creneauxHebdo == null || creneauxHebdo.isEmpty() || debut == null || fin == null || fin.isBefore(debut)) {
            return 0;
        }
        Map<DayOfWeek, Long> joursDansLaPlage = new EnumMap<>(DayOfWeek.class);
        for (LocalDate jour = debut; !jour.isAfter(fin); jour = jour.plusDays(1)) {
            joursDansLaPlage.merge(jour.getDayOfWeek(), 1L, Long::sum);
        }
        return creneauxHebdo.stream()
                .filter(c -> c.getJourSemaine() != null)
                .mapToLong(c -> joursDansLaPlage.getOrDefault(versDayOfWeek(c.getJourSemaine()), 0L))
                .sum();
    }

    /** Fin de plage ramenée à aujourd'hui : une période en cours ne compte pas les cours à venir. */
    public static LocalDate finEffective(LocalDate fin) {
        LocalDate aujourdHui = LocalDate.now();
        return fin != null && fin.isAfter(aujourdHui) ? aujourdHui : fin;
    }

    private static DayOfWeek versDayOfWeek(JourSemaine jour) {
        return switch (jour) {
            case LUNDI -> DayOfWeek.MONDAY;
            case MARDI -> DayOfWeek.TUESDAY;
            case MERCREDI -> DayOfWeek.WEDNESDAY;
            case JEUDI -> DayOfWeek.THURSDAY;
            case VENDREDI -> DayOfWeek.FRIDAY;
            case SAMEDI -> DayOfWeek.SATURDAY;
        };
    }
}
