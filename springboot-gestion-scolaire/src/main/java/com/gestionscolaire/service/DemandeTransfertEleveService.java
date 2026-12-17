package com.gestionscolaire.service;

import com.gestionscolaire.model.DemandeTransfertEleve;

import java.util.List;
import java.util.UUID;

public interface DemandeTransfertEleveService {

    /** Propose le transfert d'un élève de l'établissement courant vers un autre - cf. docs du plan. */
    DemandeTransfertEleve proposer(UUID eleveId, UUID etablissementDestinationId, String motif, UUID utilisateurProposantId);

    /**
     * Accepte la demande : crée un nouveau dossier élève indépendant dans l'établissement
     * destinataire (tenant courant), puis enregistre la sortie définitive (motif TRANSFERT) côté
     * établissement d'origine. Seul l'établissement destinataire peut accepter.
     */
    DemandeTransfertEleve accepter(UUID demandeId, UUID utilisateurTraitantId);

    /** Refuse la demande : aucun effet sur l'élève d'origine. Seul l'établissement destinataire peut refuser. */
    DemandeTransfertEleve refuser(UUID demandeId, UUID utilisateurTraitantId, String commentaire);

    /** Annule une demande encore en attente. Seul l'établissement à l'origine peut l'annuler. */
    DemandeTransfertEleve annuler(UUID demandeId, UUID utilisateurAnnulantId);

    DemandeTransfertEleve findById(UUID id);

    /** Demandes en attente reçues par l'établissement courant (destinataire). */
    List<DemandeTransfertEleve> findEntrantes();

    /** Toutes les demandes envoyées par l'établissement courant (origine), tous statuts confondus. */
    List<DemandeTransfertEleve> findSortantes();
}
