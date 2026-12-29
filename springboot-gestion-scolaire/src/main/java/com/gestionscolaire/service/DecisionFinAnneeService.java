package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;

import java.util.List;
import java.util.UUID;

public interface DecisionFinAnneeService {

    /**
     * Propose automatiquement une décision de fin d'année à partir du bulletin final
     * (passage au niveau supérieur suggéré par défaut) - cf. INS-09. Ne modifie pas
     * encore le statut de scolarité de l'élève : seule la validation le fait.
     */
    DecisionFinAnnee proposer(Eleve eleve, UUID anneeScolaireId);

    /** Campagne de fin d'année : propose automatiquement une décision pour chaque élève validé de la classe. */
    List<DecisionFinAnnee> proposerPourClasse(UUID classeId, UUID anneeScolaireId);

    /**
     * Valide la décision par l'administration : c'est cette étape, et uniquement elle,
     * qui déclenche le passage/redoublement/sortie effectif de l'élève
     * (règles de gestion INS-10 à INS-14).
     *
     * @param typeDecision choix du conseil entre passage et redoublement ; obligatoire pour un cas à examiner,
     *                     sinon la proposition est gardée quand il est absent
     */
    DecisionFinAnnee valider(UUID decisionId, UUID utilisateurValidateurId, UUID niveauValideId, com.gestionscolaire.model.enums.TypeDecision typeDecision);

    DecisionFinAnnee findById(UUID id);

    List<DecisionFinAnnee> findEnAttente(UUID anneeScolaireId);
    Page<DecisionFinAnnee> findEnAttente(UUID anneeScolaireId, Pageable pageable);

    /** Campagne de réinscription INS-04 : élèves validés (passage/redoublement) sans inscription pour cette année. */
    List<DecisionFinAnnee> findAReinscrire(UUID anneeScolaireActiveId);
}
