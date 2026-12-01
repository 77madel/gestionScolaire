package com.gestionscolaire.service;

import com.gestionscolaire.model.MatiereNiveau;

import java.util.List;
import java.util.UUID;

public interface MatiereNiveauService {
    MatiereNiveau create(MatiereNiveau matiereNiveau);
    MatiereNiveau update(UUID id, MatiereNiveau matiereNiveau);
    MatiereNiveau findById(UUID id);
    List<MatiereNiveau> findByNiveau(UUID niveauId);

    List<MatiereNiveau> findByMatiere(UUID matiereId);

    /**
     * Matières/coefficients/volumes horaires applicables à une classe : les lignes génériques
     * du niveau (sans filière) plus, le cas échéant, les lignes spécifiques à sa filière - cf. CLS-04.
     */
    List<MatiereNiveau> findApplicables(UUID niveauId, UUID filiereId);
    void deleteById(UUID id);
}
