package com.gestionscolaire.scheduler;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.taches.SuiviTaches;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Une tâche pour chaque école ouverte qui ne l'a pas arrêtée, sans les universités ; l'échec de l'une n'arrête pas les autres.
 * Chaque passage laisse une trace. Un échec est repris deux fois, puis signalé à la direction (cahier V2, § 5.1).
 */
@Component
@RequiredArgsConstructor
@Slf4j
class ParEcole {

    private record Cle(UUID ecole, TacheAuto tache) {
    }

    private record Echec(Runnable action, int essais) {
    }

    private final EtablissementRepository etablissementRepository;
    private final SuiviTaches suivi;
    private final Map<Cle, Echec> echecs = new ConcurrentHashMap<>();

    void executer(TacheAuto tache, Runnable action) {
        Set<UUID> sans = suivi.ecolesSans(tache);
        for (Etablissement etablissement : etablissementRepository.findAll()) {
            Cle cle = new Cle(etablissement.getId(), tache);
            if (!etablissement.isStatutActif() || etablissement.getProfil().moduleActif(Module.LMD) || sans.contains(etablissement.getId())) {
                echecs.remove(cle);
                continue;
            }
            if (!tache.isFrequente()) {
                echecs.remove(cle);
            }
            passer(cle, action);
        }
    }

    /** Les tâches fréquentes repassent d'elles-mêmes. */
    @Scheduled(cron = "0 15,45 * * * *")
    void reprendre() {
        echecs.forEach((cle, echec) -> {
            if (cle.tache().isFrequente()) {
                return;
            }
            if (suivi.ecolesSans(cle.tache()).contains(cle.ecole())) {
                echecs.remove(cle);
            } else {
                passer(cle, echec.action());
            }
        });
    }

    @Scheduled(cron = "0 55 0 * * *")
    void nettoyer() {
        suivi.nettoyer();
    }

    private void passer(Cle cle, Runnable action) {
        try {
            TenantContext.set(cle.ecole());
            try {
                action.run();
            } catch (RuntimeException e) {
                log.error("Échec de la tâche {} pour l'établissement {}", cle.tache(), cle.ecole(), e);
                int essai = echecs.merge(cle, new Echec(action, 1), (avant, x) -> new Echec(action, avant.essais() + 1)).essais();
                suivi.echec(cle.tache(), e, essai);
                if (essai >= SuiviTaches.ESSAIS && !cle.tache().isFrequente()) {
                    echecs.remove(cle);
                }
                return;
            }
            echecs.remove(cle);
            suivi.reussite(cle.tache());
        } catch (RuntimeException e) {
            log.error("Trace impossible pour la tâche {} et l'établissement {}", cle.tache(), cle.ecole(), e);
        } finally {
            TenantContext.clear();
        }
    }
}
