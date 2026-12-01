package com.gestionscolaire.service;

import com.gestionscolaire.model.PaiementScolarite;

import java.util.List;
import java.util.UUID;

public interface PaiementScolariteService {
    PaiementScolarite enregistrerPaiement(PaiementScolarite paiement);
    PaiementScolarite findById(UUID id);
    List<PaiementScolarite> findByEleveEtAnnee(UUID eleveId, UUID anneeScolaireId);
    void deleteById(UUID id);
}
