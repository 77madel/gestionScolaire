package com.gestionscolaire.scheduler;

import com.gestionscolaire.service.DossierInscriptionService;
import com.gestionscolaire.service.PreinscriptionService;
import com.gestionscolaire.service.RelancePiecesService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Rappels des inscriptions, école par école. */
@Component
@RequiredArgsConstructor
public class InscriptionSchedulerJob {

    private final ParEcole parEcole;
    private final DossierInscriptionService dossierService;
    private final RelancePiecesService relanceService;
    private final PreinscriptionService preinscriptionService;

    @Scheduled(cron = "0 25 7-18 * * *")
    public void rappelerLaDirection() {
        parEcole.executer("rappel des inscriptions à valider", dossierService::rappeler);
    }

    @Scheduled(cron = "0 40 8 * * *")
    public void relancerLesFamilles() {
        parEcole.executer("rappel des pièces manquantes", relanceService::relancerAutomatiquement);
    }

    @Scheduled(cron = "0 50 3 * * *")
    public void effacerLesPreinscriptionsAnciennes() {
        parEcole.executer("effacement des préinscriptions anciennes", preinscriptionService::effacerAnciennes);
    }
}
