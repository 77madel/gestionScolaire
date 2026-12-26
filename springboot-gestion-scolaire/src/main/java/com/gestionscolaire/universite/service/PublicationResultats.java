package com.gestionscolaire.universite.service;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Prévient les étudiants quand la date de publication choisie arrive. L'affichage, lui, ne dépend que de la date. */
@Slf4j
@Component
@RequiredArgsConstructor
class PublicationResultats {

    private final ProcesVerbalRepository pvRepository;
    private final JuryService juryService;

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    void annoncer() {
        for (ProcesVerbal pv : pvRepository.aAnnoncer(LocalDateTime.now())) {
            TenantContext.set(pv.getEtablissementId());
            try {
                juryService.annoncer(pv.getId());
            } catch (RuntimeException e) {
                log.error("Les étudiants du {} n'ont pas été prévenus", pv.getNumero(), e);
            } finally {
                TenantContext.clear();
            }
        }
    }
}
