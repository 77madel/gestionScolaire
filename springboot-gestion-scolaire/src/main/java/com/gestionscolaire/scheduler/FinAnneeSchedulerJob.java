package com.gestionscolaire.scheduler;

import com.gestionscolaire.examens.SessionsExamen;
import com.gestionscolaire.passage.CampagnePassage;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Dossiers d'examen à corriger le matin, propositions de passage la nuit, après le calcul des bulletins. */
@Component
@RequiredArgsConstructor
public class FinAnneeSchedulerJob {

    private final ParEcole parEcole;
    private final SessionsExamen examens;
    private final CampagnePassage passage;

    @Scheduled(cron = "0 10 7 * * *")
    public void suivreLesExamens() {
        parEcole.executer(TacheAuto.DOSSIERS_EXAMEN, examens::suivre);
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void proposerLesPassages() {
        parEcole.executer(TacheAuto.FIN_ANNEE, passage::proposer);
    }
}
