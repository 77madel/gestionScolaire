package com.gestionscolaire.regles;

import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.enums.JourSemaine;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Les créneaux hebdomadaires comptent une fois par semaine de la plage, pas une seule fois. */
class CreneauxSurPlageTest {

    private CreneauEdt creneau(JourSemaine jour) {
        CreneauEdt c = new CreneauEdt();
        c.setJourSemaine(jour);
        return c;
    }

    @Test
    void unTrimestreCompteChaqueCreneauUneFoisParSemaine() {
        // Du lundi 05/10/2026 au dimanche 27/12/2026 : 12 semaines complètes, 2 créneaux par semaine.
        long total = CreneauxSurPlage.compter(List.of(creneau(JourSemaine.LUNDI), creneau(JourSemaine.MERCREDI)),
                LocalDate.of(2026, 10, 5), LocalDate.of(2026, 12, 27));
        assertThat(total).isEqualTo(24);
    }

    @Test
    void sansEmploiDuTempsIlNYAAucunCreneau() {
        assertThat(CreneauxSurPlage.compter(List.of(), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31))).isZero();
    }
}
