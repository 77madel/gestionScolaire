package com.gestionscolaire.scheduler;

import com.gestionscolaire.classes.EffectifsService;
import com.gestionscolaire.edt.PropositionEdtService;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Classes presque pleines le matin, premier emploi du temps proposé la nuit. */
@Component
@RequiredArgsConstructor
public class ClassesSchedulerJob {

    private final ParEcole parEcole;
    private final EffectifsService effectifs;
    private final PropositionEdtService propositions;

    @Scheduled(cron = "0 20 7 * * *")
    public void signalerLesClassesPleines() {
        parEcole.executer(TacheAuto.CLASSES_PLEINES, effectifs::alerter);
    }

    @Scheduled(cron = "0 45 2 * * *")
    public void proposerLesEmploisDuTemps() {
        parEcole.executer(TacheAuto.PREMIER_EMPLOI_DU_TEMPS, propositions::proposer);
    }
}
