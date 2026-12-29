package com.gestionscolaire.service;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.SituationPaiementEleveDto;
import com.gestionscolaire.dto.StatistiqueFinanciereDto;
import com.gestionscolaire.model.PaiementScolarite;

import java.util.List;
import java.util.UUID;

public interface PaiementScolariteService {
    PaiementScolarite enregistrerPaiement(PaiementScolarite paiement);
    PaiementScolarite findById(UUID id);
    List<PaiementScolarite> findByEleveEtAnnee(UUID eleveId, UUID anneeScolaireId);

    /** Demande l'annulation d'un paiement ; il compte tant que la demande n'est pas acceptée. */
    PaiementScolarite demanderAnnulation(UUID id, String motif, Utilisateur demandeur);

    /** Annule le paiement demandé : le reçu garde son numéro et la somme est de nouveau due. Refusé à la personne qui a encaissé. */
    PaiementScolarite accepterAnnulation(UUID id, Utilisateur administrateur);

    PaiementScolarite refuserAnnulation(UUID id);


    /**
     * Relie les différents types de paiement (frais d'inscription, tranches de scolarité) au
     * montant attendu (cf. GrilleTarifaire) pour cet élève/cette année, et signale un éventuel
     * retard par échéance dépassée non couverte - cf. EcheanceScolarite.
     */
    SituationPaiementDto situation(UUID eleveId, UUID anneeScolaireId);

    /** Même calcul que situation(), pour tous les élèves inscrits d'une classe à la fois. */
    List<SituationPaiementEleveDto> situationParClasse(UUID classeId, UUID anneeScolaireId);

    /**
     * Élèves de l'établissement, toutes classes confondues, ayant un montant encore dû pour cette
     * année (en retard d'échéance ou simplement pas encore soldés) - cf. signalement "avoir des
     * alertes pour les élèves en retard de paiement ou qui n'ont pas soldé leur scolarité".
     */
    List<SituationPaiementEleveDto> alertesPaiement(UUID anneeScolaireId);

    /**
     * Chiffre d'affaires, recouvrement et comparaison avec les années précédentes - cf.
     * signalement "pas de chiffre d'affaires global, de statistiques financières détaillées".
     */
    StatistiqueFinanciereDto statistiquesFinancieres(UUID anneeScolaireId);

    /** Paiements soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    List<PaiementScolarite> findSupprimes();

    /** Annule une suppression : le paiement redevient visible normalement. */
    PaiementScolarite restaurer(UUID id);
}
