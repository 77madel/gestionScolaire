package com.gestionscolaire.scheduler;

import com.gestionscolaire.frais.CaisseJourneeService;
import com.gestionscolaire.frais.RappelEcheanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Rappels d'échéance le matin, caisses à compter le soir. */
@Component
@RequiredArgsConstructor
public class FraisSchedulerJob {

    private final ParEcole parEcole;
    private final RappelEcheanceService rappels;
    private final CaisseJourneeService caisses;

    @Scheduled(cron = "0 10 9 * * *")
    public void rappelerLesEcheances() {
        parEcole.executer("rappel des échéances", rappels::rappeler);
    }

    @Scheduled(cron = "0 30 17 * * *")
    public void rappelerLesCaisses() {
        parEcole.executer("rappel des caisses à compter", caisses::rappelerLeComptage);
    }
}
