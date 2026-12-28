package com.gestionscolaire.scheduler;

import com.gestionscolaire.service.SurveillanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Toutes les heures : espace disque et dernière sauvegarde. */
@Component
@RequiredArgsConstructor
public class SurveillanceSchedulerJob {

    private final SurveillanceService surveillanceService;

    @Scheduled(cron = "0 10 * * * *")
    public void verifier() {
        surveillanceService.verifier();
    }
}
