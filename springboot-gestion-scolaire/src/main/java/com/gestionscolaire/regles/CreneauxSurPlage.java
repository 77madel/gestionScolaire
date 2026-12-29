package com.gestionscolaire.regles;

import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.EmploiDuTemps;
import com.gestionscolaire.model.enums.DemiJournee;
import com.gestionscolaire.model.enums.JourSemaine;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
        return compter(creneauxHebdo, debut, fin, Set.of(), false);
    }

    /** fermes : jours sans cours, qui ne comptent pas. demiJournee : plusieurs cours d'une même demi-journée comptent une fois. */
    public static long compter(List<CreneauEdt> creneauxHebdo, LocalDate debut, LocalDate fin, Set<LocalDate> fermes, boolean demiJournee) {
        if (creneauxHebdo == null || creneauxHebdo.isEmpty() || debut == null || fin == null || fin.isBefore(debut)) {
            return 0;
        }
        long total = 0;
        Set<String> demiJournees = new HashSet<>();
        for (CreneauEdt c : creneauxHebdo) {
            if (c.getJourSemaine() == null) {
                continue;
            }
            // Un cours ne compte que pendant la version de l'emploi du temps qui le porte.
            EmploiDuTemps version = c.getEmploiDuTemps();
            LocalDate du = version == null || version.getDateEffet() == null || version.getDateEffet().isBefore(debut) ? debut : version.getDateEffet();
            LocalDate au = version == null || version.getFinEffet() == null || version.getFinEffet().isAfter(fin) ? fin : version.getFinEffet();
            LocalDate premier = du.with(TemporalAdjusters.nextOrSame(versDayOfWeek(c.getJourSemaine())));
            for (LocalDate jour = premier; !jour.isAfter(au); jour = jour.plusWeeks(1)) {
                if (!fermes.contains(jour) && (!demiJournee || demiJournees.add(jour + "/" + DemiJournee.de(c.getHeureDebut())))) {
                    total++;
                }
            }
        }
        return total;
    }

    /** Fin de plage ramenée à aujourd'hui : une période en cours ne compte pas les cours à venir. */
    public static LocalDate finEffective(LocalDate fin) {
        LocalDate aujourdHui = LocalDate.now();
        return fin != null && fin.isAfter(aujourdHui) ? aujourdHui : fin;
    }

    public static DayOfWeek versDayOfWeek(JourSemaine jour) {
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
