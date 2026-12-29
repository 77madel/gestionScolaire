package com.gestionscolaire.scheduler;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.DossierInscriptionService;
import com.gestionscolaire.service.PreinscriptionService;
import com.gestionscolaire.service.RelancePiecesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Rappels des inscriptions, école par école ; l'échec de l'une n'arrête pas les autres. */
@Component
@RequiredArgsConstructor
@Slf4j
public class InscriptionSchedulerJob {

    private final EtablissementRepository etablissementRepository;
    private final DossierInscriptionService dossierService;
    private final RelancePiecesService relanceService;
    private final PreinscriptionService preinscriptionService;

    @Scheduled(cron = "0 25 7-18 * * *")
    public void rappelerLaDirection() {
        parEcole("rappel des inscriptions à valider", dossierService::rappeler);
    }

    @Scheduled(cron = "0 40 8 * * *")
    public void relancerLesFamilles() {
        parEcole("rappel des pièces manquantes", relanceService::relancerAutomatiquement);
    }

    @Scheduled(cron = "0 50 3 * * *")
    public void effacerLesPreinscriptionsAnciennes() {
        parEcole("effacement des préinscriptions anciennes", preinscriptionService::effacerAnciennes);
    }

    private void parEcole(String tache, Runnable action) {
        for (Etablissement etablissement : etablissementRepository.findAll()) {
            if (!etablissement.isStatutActif() || etablissement.getProfil().moduleActif(Module.LMD)) {
                continue;
            }
            try {
                TenantContext.set(etablissement.getId());
                action.run();
            } catch (RuntimeException e) {
                log.error("Échec de la tâche « {} » pour l'établissement {}", tache, etablissement.getId(), e);
            } finally {
                TenantContext.clear();
            }
        }
    }
}
