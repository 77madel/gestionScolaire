package com.gestionscolaire.service;

import com.gestionscolaire.model.GrilleTarifaire;

import java.util.List;
import java.util.UUID;

public interface GrilleTarifaireService {
    GrilleTarifaire create(GrilleTarifaire grilleTarifaire);
    GrilleTarifaire update(UUID id, GrilleTarifaire grilleTarifaire);
    GrilleTarifaire findById(UUID id);
    List<GrilleTarifaire> findByAnneeScolaire(UUID anneeScolaireId);
    void deleteById(UUID id);
}
