package com.gestionscolaire.service;

import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Inscription;

import java.util.List;
import java.util.UUID;

public interface CarteEleveService {

    /**
     * Génère automatiquement la carte d'un élève dès que son inscription est validée
     * - cf. CRT-01. Incrémente le numéro de version si une carte existe déjà pour
     * la même année scolaire (duplicata).
     */
    CarteEleve genererPourInscription(Inscription inscription);

    CarteEleve findById(UUID id);

    List<CarteEleve> historique(UUID eleveId);

    CarteEleve dernierePourAnnee(UUID eleveId, UUID anneeScolaireId);

    /**
     * Réémet une carte (carte perdue/abîmée) : annule l'ancienne et génère une nouvelle
     * version pour le même élève et la même année scolaire - cf. CRT-06.
     */
    CarteEleve dupliquer(UUID carteExistanteId);

    void annuler(UUID id);
}
