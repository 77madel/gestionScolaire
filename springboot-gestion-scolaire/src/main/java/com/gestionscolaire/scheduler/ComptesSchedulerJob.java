package com.gestionscolaire.scheduler;

import com.gestionscolaire.acces.CodeConnexionService;
import com.gestionscolaire.acces.ComptesTermines;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Chaque nuit : ferme les comptes dont le dernier jour est passé, et efface les vieux codes de connexion. */
@Component
@RequiredArgsConstructor
public class ComptesSchedulerJob {

    private final ComptesTermines comptesTermines;
    private final CodeConnexionService codeConnexionService;

    @Scheduled(cron = "0 5 0 * * *")
    public void nuit() {
        comptesTermines.fermer();
        codeConnexionService.effacerAnciens();
    }
}
