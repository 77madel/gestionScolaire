package com.gestionscolaire.scheduler;

import com.gestionscolaire.absences.*;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Messages d'absence aux familles, appels oubliés, et élèves à suivre chaque lundi. */
@Component
@RequiredArgsConstructor
public class AbsencesSchedulerJob {

    private final ParEcole parEcole;
    private final MessagesAbsenceService messages;
    private final RappelsAppelService rappels;
    private final SeuilsAbsenceService seuils;

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void envoyerLesMessages() {
        parEcole.executer(TacheAuto.MESSAGES_ABSENCE, messages::envoyerLesMessagesDus);
    }

    @Scheduled(cron = "0 */5 6-19 * * MON-SAT")
    public void rappelerLesAppels() {
        parEcole.executer(TacheAuto.RAPPEL_APPELS, rappels::rappeler);
    }

    @Scheduled(cron = "0 0 8 * * MON")
    public void signalerLesRisques() {
        parEcole.executer(TacheAuto.DECROCHAGE, seuils::signalerLesRisques);
    }
}
