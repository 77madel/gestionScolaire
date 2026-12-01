package com.gestionscolaire.service;

import com.gestionscolaire.model.BulletinMatiere;

import java.util.List;
import java.util.UUID;

public interface BulletinMatiereService {
    BulletinMatiere create(BulletinMatiere bulletinMatiere);
    BulletinMatiere update(UUID id, BulletinMatiere bulletinMatiere);
    BulletinMatiere findById(UUID id);
    List<BulletinMatiere> findByBulletin(UUID bulletinId);
    void deleteById(UUID id);

    /**
     * Saisit l'appréciation de matière du bulletin ; réservé à l'enseignant affecté à cette
     * classe/matière (ou à l'administration/la pédagogie) - cf. NOT-04.
     */
    BulletinMatiere saisirAppreciation(UUID id, String appreciation);
}
