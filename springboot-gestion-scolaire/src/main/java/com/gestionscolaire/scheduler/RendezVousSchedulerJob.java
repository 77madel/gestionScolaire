package com.gestionscolaire.scheduler;

import com.gestionscolaire.messages.RendezVousService;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Rappel aux parents, la veille d'un rendez-vous. */
@Component
@RequiredArgsConstructor
public class RendezVousSchedulerJob {

    private final ParEcole parEcole;
    private final RendezVousService rendezVous;

    @Scheduled(cron = "0 0 17 * * *")
    public void rappeler() {
        parEcole.executer(TacheAuto.RAPPEL_RENDEZ_VOUS, rendezVous::rappeler);
    }
}
