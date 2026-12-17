package com.gestionscolaire.service;

import com.gestionscolaire.model.EcheanceScolarite;

import java.util.List;
import java.util.UUID;

public interface EcheanceScolariteService {
    EcheanceScolarite create(EcheanceScolarite echeance);
    EcheanceScolarite update(UUID id, EcheanceScolarite echeance);
    EcheanceScolarite findById(UUID id);
    List<EcheanceScolarite> findByAnneeScolaire(UUID anneeScolaireId);
    void deleteById(UUID id);
}
