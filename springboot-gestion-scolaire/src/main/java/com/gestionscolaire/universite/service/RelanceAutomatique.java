package com.gestionscolaire.universite.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Chaque matin : relance des impayés dans les universités qui l'ont choisi (EF-FIN-11), remontée des demandes sans réponse (EF-REC-03), rappels de la bibliothèque (EF-BIB-04). */
@Component
@RequiredArgsConstructor
public class RelanceAutomatique {

    private final ParUniversite parUniversite;
    private final RelanceService relanceService;
    private final DemandeService demandeService;
    private final PretService pretService;

    @Scheduled(cron = "0 0 8 * * *")
    public void relancer() {
        parUniversite.executer("relance des impayés", relanceService::relancerAutomatiquement);
    }

    @Scheduled(cron = "0 30 7 * * *")
    public void remonter() {
        parUniversite.executer("remontée des demandes sans réponse", demandeService::remonterSansReponse);
    }

    @Scheduled(cron = "0 0 7 * * *")
    public void rappelerLesLivres() {
        parUniversite.executer("rappels de la bibliothèque", pretService::rappeler);
    }
}
