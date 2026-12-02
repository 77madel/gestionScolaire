package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.BulletinMatiere;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.repository.BulletinMatiereRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.BulletinMatiereService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class BulletinMatiereServiceImpl implements BulletinMatiereService {

    private final BulletinMatiereRepository bulletinMatiereRepository;
    private final SecurityService securityService;

    @Override
    public BulletinMatiere create(BulletinMatiere bulletinMatiere) {
        return bulletinMatiereRepository.save(bulletinMatiere);
    }

    @Override
    public BulletinMatiere update(UUID id, BulletinMatiere bulletinMatiere) {
        findById(id);
        bulletinMatiere.setId(id);
        return bulletinMatiereRepository.save(bulletinMatiere);
    }

    @Override
    @Transactional(readOnly = true)
    public BulletinMatiere findById(UUID id) {
        BulletinMatiere bulletinMatiere = bulletinMatiereRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bulletin_Matiere", id));
        securityService.verifierMemeEtablissement(bulletinMatiere.getEtablissementId());
        return bulletinMatiere;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BulletinMatiere> findByBulletin(UUID bulletinId) {
        return bulletinMatiereRepository.findByBulletinId(bulletinId);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        bulletinMatiereRepository.deleteById(id);
    }

    @Override
    public BulletinMatiere saisirAppreciation(UUID id, String appreciation) {
        BulletinMatiere ligne = findById(id);
        if (ligne.getBulletin().getStatut() == StatutBulletin.PUBLIE) {
            throw new RegleGestionException(
                    "Ce bulletin est déjà publié : passez par une nouvelle version pour corriger une appréciation.");
        }
        securityService.verifierEnseignantAffecte(ligne.getBulletin().getClasse().getId(), ligne.getMatiere().getId());
        ligne.setAppreciationMatiere(appreciation);
        return bulletinMatiereRepository.save(ligne);
    }
}
