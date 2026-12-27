package com.gestionscolaire.universite.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Chaque matin : relance des impayés dans les universités qui l'ont choisi (EF-FIN-11), remontée des demandes sans réponse (EF-REC-03), rappels de la bibliothèque (EF-BIB-04), fins de contrat (EF-ENS-08), avis des étudiants (EF-ENS-09), pièces à renouveler (EF-DOS-08). */
@Component
@RequiredArgsConstructor
public class RelanceAutomatique {

    private final ParUniversite parUniversite;
    private final RelanceService relanceService;
    private final DemandeService demandeService;
    private final PretService pretService;
    private final AnnonceCours annonceCours;
    private final ContratService contratService;
    private final EnqueteService enqueteService;
    private final PieceEtudiantService pieceEtudiantService;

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

    @Scheduled(cron = "0 15 7 * * *")
    public void signalerLesContrats() {
        parUniversite.executer("fins de contrat", contratService::signalerFins);
    }

    @Scheduled(cron = "0 45 7 * * *")
    public void suivreLesAvis() {
        parUniversite.executer("avis des étudiants", enqueteService::suivre);
    }

    @Scheduled(cron = "0 20 7 * * *")
    public void rappelerLesPieces() {
        parUniversite.executer("pièces à renouveler", pieceEtudiantService::rappeler);
    }

    @Scheduled(cron = "0 5 * * * *")
    public void annoncerLesCours() {
        parUniversite.executer("documents et devoirs publiés", annonceCours::annoncer);
    }
}
