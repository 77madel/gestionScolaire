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

    /** Une seule carte valable par élève et par année. */
    void annulerActives(UUID eleveId, UUID anneeScolaireId);

    /** Adresse ouverte par le QR code de la carte. */
    String lien(CarteEleve carte);

    /** PDF de la carte, refait s'il n'existe pas ou plus. */
    byte[] pdf(CarteEleve carte);

    /** Contrôle sans compte : la carte est-elle valide ? */
    boolean estValide(String code);

    /** Contrôle par le personnel de l'établissement. */
    com.gestionscolaire.dto.ControleCarteDto controler(String code);
}
