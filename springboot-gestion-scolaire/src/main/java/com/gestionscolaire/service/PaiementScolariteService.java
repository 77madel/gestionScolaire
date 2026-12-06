package com.gestionscolaire.service;

import com.gestionscolaire.model.PaiementScolarite;

import java.util.List;
import java.util.UUID;

public interface PaiementScolariteService {
    PaiementScolarite enregistrerPaiement(PaiementScolarite paiement);
    PaiementScolarite findById(UUID id);
    List<PaiementScolarite> findByEleveEtAnnee(UUID eleveId, UUID anneeScolaireId);
    void deleteById(UUID id);

    /** Paiements soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    List<PaiementScolarite> findSupprimes();

    /** Annule une suppression : le paiement redevient visible normalement. */
    PaiementScolarite restaurer(UUID id);
}
