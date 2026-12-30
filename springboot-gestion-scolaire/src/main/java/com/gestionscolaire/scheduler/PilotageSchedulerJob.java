package com.gestionscolaire.scheduler;

import com.gestionscolaire.pilotage.DemandesEtat;
import com.gestionscolaire.pilotage.SyntheseSemaine;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Synthèse de la semaine, le jour choisi par l'école, et rappel des états à rendre à l'administration. */
@Component
@RequiredArgsConstructor
public class PilotageSchedulerJob {

    private final ParEcole parEcole;
    private final SyntheseSemaine synthese;
    private final DemandesEtat etats;

    @Scheduled(cron = "0 10 7 * * *")
    public void annoncerLaSynthese() {
        parEcole.executer(TacheAuto.SYNTHESE, synthese::annoncer);
    }

    @Scheduled(cron = "0 25 7 * * *")
    public void rappelerLesEtats() {
        parEcole.executer(TacheAuto.ETATS_A_RENDRE, etats::rappeler);
    }
}
