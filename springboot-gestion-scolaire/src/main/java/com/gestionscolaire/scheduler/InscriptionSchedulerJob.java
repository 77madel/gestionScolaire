package com.gestionscolaire.scheduler;

import com.gestionscolaire.service.DossierInscriptionService;
import com.gestionscolaire.service.RelancePiecesService;
import com.gestionscolaire.taches.TacheAuto;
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

    @Scheduled(cron = "0 25 7-18 * * *")
    public void rappelerLaDirection() {
        parEcole.executer(TacheAuto.INSCRIPTIONS_A_VALIDER, dossierService::rappeler);
    }

    @Scheduled(cron = "0 40 8 * * *")
    public void relancerLesFamilles() {
        parEcole.executer(TacheAuto.PIECES_MANQUANTES, relanceService::relancerAutomatiquement);
    }
}
