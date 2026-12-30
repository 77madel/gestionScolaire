package com.gestionscolaire.scheduler;

import com.gestionscolaire.personnel.ContratsPersonnel;
import com.gestionscolaire.personnel.HeuresPersonnel;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Heures des enseignants relevées la nuit, contrats à renouveler le matin, et état du mois passé le premier jour du mois. */
@Component
@RequiredArgsConstructor
public class PersonnelSchedulerJob {

    /** Un appel fait sans internet peut arriver jusqu'à une semaine après. */
    private static final int JOURS_RELEVES = 8;

    private final ParEcole parEcole;
    private final HeuresPersonnel heures;
    private final ContratsPersonnel contrats;

    @Scheduled(cron = "0 40 1 * * *")
    public void releverLesHeures() {
        parEcole.executer(TacheAuto.RELEVE_HEURES, () -> heures.relever(LocalDate.now().minusDays(JOURS_RELEVES), LocalDate.now().minusDays(1)));
    }

    @Scheduled(cron = "0 20 7 * * *")
    public void rappelerLesContrats() {
        parEcole.executer(TacheAuto.CONTRATS, contrats::rappeler);
    }

    @Scheduled(cron = "0 30 7 1 * *")
    public void annoncerLesHeures() {
        parEcole.executer(TacheAuto.HEURES_DU_MOIS, heures::annoncerLeMois);
    }
}
