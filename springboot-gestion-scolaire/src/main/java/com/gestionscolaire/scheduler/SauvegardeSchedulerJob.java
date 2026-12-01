package com.gestionscolaire.scheduler;

import com.gestionscolaire.backup.BackupService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tous les jours à 1h du matin (avant la génération des bulletins à 2h) : sauvegarde complète
 * de la base de données - cf. "Sauvegarde &amp; reprise".
 */
@Component
@RequiredArgsConstructor
public class SauvegardeSchedulerJob {

    private final BackupService backupService;

    @Scheduled(cron = "0 0 1 * * *")
    public void sauvegarderQuotidiennement() {
        backupService.executerSauvegardePlanifiee();
    }
}
