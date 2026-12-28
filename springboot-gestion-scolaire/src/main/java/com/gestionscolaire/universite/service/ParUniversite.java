package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Hors requête, aucun établissement n'est posé : une tâche programmée travaille au nom de chaque université. L'échec de l'une n'arrête pas les autres. */
@Component
@RequiredArgsConstructor
@Slf4j
class ParUniversite {

    private final EtablissementRepository etablissementRepository;

    void executer(String tache, Runnable action) {
        for (Etablissement etablissement : etablissementRepository.findAll()) {
            if (!etablissement.isStatutActif() || !etablissement.getProfil().moduleActif(Module.LMD)) {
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
