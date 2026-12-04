package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AnneeScolaireService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AnneeScolaireServiceImpl implements AnneeScolaireService {

    private final AnneeScolaireRepository anneeScolaireRepository;
    private final EtablissementRepository etablissementRepository;
    private final SecurityService securityService;

    @Override
    public AnneeScolaire create(AnneeScolaire anneeScolaire) {
        return anneeScolaireRepository.save(anneeScolaire);
    }

    @Override
    public AnneeScolaire update(UUID id, AnneeScolaire anneeScolaire) {
        findById(id);
        anneeScolaire.setId(id);
        return anneeScolaireRepository.save(anneeScolaire);
    }

    @Override
    @Transactional(readOnly = true)
    public AnneeScolaire findById(UUID id) {
        AnneeScolaire anneeScolaire = anneeScolaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
        securityService.verifierMemeEtablissement(anneeScolaire.getEtablissementId());
        return anneeScolaire;
    }

    @Override
    @Transactional(readOnly = true)
    public AnneeScolaire findActive() {
        return anneeScolaireRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Aucune année scolaire active n'est définie"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnneeScolaire> findAll() {
        return anneeScolaireRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    public AnneeScolaire activer(UUID id) {
        AnneeScolaire nouvelle = findById(id);

        // Une seule année active à la fois PAR ÉTABLISSEMENT : l'ancienne année active du même
        // établissement (si différente) est automatiquement archivée.
        anneeScolaireRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, nouvelle.getEtablissementId())
                .filter(actuelle -> !actuelle.getId().equals(id))
                .ifPresent(actuelle -> {
                    actuelle.setStatut(StatutAnneeScolaire.ARCHIVEE);
                    anneeScolaireRepository.save(actuelle);
                });

        nouvelle.setStatut(StatutAnneeScolaire.ACTIVE);
        AnneeScolaire activee = anneeScolaireRepository.save(nouvelle);

        // Etablissement.anneeScolaireActive est une deuxième source de vérité, lue par les
        // statistiques, la génération planifiée des bulletins et la vérification d'affectation
        // enseignant/matière (cf. StatistiqueServiceImpl, BulletinSchedulerJob, SecurityService) -
        // sans cette synchronisation elle restait désynchronisée du statut ACTIVE ci-dessus.
        etablissementRepository.findById(activee.getEtablissementId())
                .ifPresent(etablissement -> {
                    etablissement.setAnneeScolaireActive(activee);
                    etablissementRepository.save(etablissement);
                });

        return activee;
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        anneeScolaireRepository.deleteById(id);
    }
}
