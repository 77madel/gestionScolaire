package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Relance les impayés chaque matin, dans les universités qui l'ont choisi (EF-FIN-11). */
@Component
@RequiredArgsConstructor
@Slf4j
public class RelanceAutomatique {

    private final EtablissementRepository etablissementRepository;
    private final RelanceService relanceService;

    /** Hors requête, aucun établissement n'est posé : on travaille au nom de chacun. L'échec de l'un n'arrête pas les autres. */
    @Scheduled(cron = "0 0 8 * * *")
    public void relancer() {
        for (Etablissement etablissement : etablissementRepository.findAll()) {
            if (!etablissement.isStatutActif() || !etablissement.getProfil().moduleActif(Module.LMD)) {
                continue;
            }
            try {
                TenantContext.set(etablissement.getId());
                relanceService.relancerAutomatiquement();
            } catch (RuntimeException e) {
                log.error("Échec des relances automatiques pour l'établissement {}", etablissement.getId(), e);
            } finally {
                TenantContext.clear();
            }
        }
    }
}
