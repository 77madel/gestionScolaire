package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.PassageDtos.ChoixConseilDto;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Periode;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DecisionFinAnneeService {

    /**
     * Propose automatiquement une décision de fin d'année à partir du bulletin final
     * (passage au niveau supérieur suggéré par défaut) - cf. INS-09. Ne modifie pas
     * encore le statut de scolarité de l'élève : seule la validation le fait.
     */
    DecisionFinAnnee proposer(Eleve eleve, UUID anneeScolaireId);

    /** Campagne de fin d'année : propose automatiquement une décision pour chaque élève validé de la classe. */
    Propositions proposerPourClasse(UUID classeId, UUID anneeScolaireId);

    /** refus : élèves pour qui rien ne peut être proposé, avec la raison. */
    record Propositions(List<DecisionFinAnnee> faites, List<Refus> refus) {
    }

    record Refus(Eleve eleve, String raison) {
    }

    /**
     * Valide la décision par l'administration : c'est cette étape, et uniquement elle,
     * qui déclenche le passage/redoublement/sortie effectif de l'élève
     * (règles de gestion INS-10 à INS-14).
     * Le choix du conseil est obligatoire pour un cas à examiner ; ailleurs, sans choix, la proposition est gardée.
     */
    DecisionFinAnnee valider(UUID decisionId, UUID utilisateurValidateurId, ChoixConseilDto choix);

    /** Défait une décision prise par erreur, avant l'admission dans la nouvelle classe. */
    DecisionFinAnnee rouvrir(UUID id);

    /** Prépare le dossier de cet élève dans cette année ; rend la raison si ce n'est pas possible, sinon null. */
    String reinscrire(UUID decisionId, UUID anneeId);

    /** Dernière période de l'année, dont le bulletin est exigé pour décider. */
    Optional<Periode> periodeFinale(UUID anneeScolaireId);

    DecisionFinAnnee findById(UUID id);

    List<DecisionFinAnnee> findEnAttente(UUID anneeScolaireId);
    Page<DecisionFinAnnee> findEnAttente(UUID anneeScolaireId, Pageable pageable);

    /** Campagne de réinscription INS-04 : élèves validés (passage/redoublement) sans inscription pour cette année. */
    List<DecisionFinAnnee> findAReinscrire(UUID anneeScolaireActiveId);
}
