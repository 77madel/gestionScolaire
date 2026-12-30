package com.gestionscolaire.scheduler;

import com.gestionscolaire.donnees.ConservationDonnees;
import com.gestionscolaire.donnees.DemandesDonnees;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Effacement des données trop anciennes (DCP-06) et rappel des demandes des familles (DCP-04). */
@Component
@RequiredArgsConstructor
public class DonneesSchedulerJob {

    private final ParEcole parEcole;
    private final ConservationDonnees conservation;
    private final DemandesDonnees demandes;

    @Scheduled(cron = "0 50 3 * * *")
    public void effacer() {
        parEcole.executer(TacheAuto.EFFACEMENT, conservation::effacer);
    }

    @Scheduled(cron = "0 35 7 * * *")
    public void rappelerLesDemandes() {
        parEcole.executer(TacheAuto.DEMANDES_DONNEES, demandes::rappeler);
    }
}
