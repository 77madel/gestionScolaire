package com.gestionscolaire.absences;

import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.regles.CreneauxSurPlage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/** Nombre d'appels qu'une classe devait avoir : sans les jours fermés, et par demi-journée au premier cycle si l'école fait l'appel ainsi. */
@Component
@RequiredArgsConstructor
public class CoursPrevus {

    private final JoursNonTravaillesService calendrier;
    private final ReglageAbsenceService reglages;

    public long compter(List<CreneauEdt> cours, LocalDate debut, LocalDate fin) {
        if (cours == null || cours.isEmpty() || debut == null || fin == null || fin.isBefore(debut)) {
            return 0;
        }
        boolean demiJournee = cours.get(0).getClasse().getNiveau().getCycle() == Cycle.FONDAMENTAL_1 && reglages.courant().isDemiJourneeCycle1();
        return CreneauxSurPlage.compter(cours, debut, fin, calendrier.jours(debut, fin), demiJournee);
    }
}
