package com.gestionscolaire.repository;

import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.TypeDecision;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DecisionFinAnneeRepository extends JpaRepository<DecisionFinAnnee, UUID> {

    Optional<DecisionFinAnnee> findByEleveIdAndAnneeScolaireId(UUID eleveId, UUID anneeScolaireId);

    /** Décompte par type pour le calcul du taux de réussite - cf. STA-01. */
    long countByAnneeScolaireIdAndStatutAndTypeDecision(UUID anneeScolaireId, StatutDecision statut, TypeDecision typeDecision);

    /** Élèves en attente de décision de l'administration (cf. règles de gestion : pas de bascule par défaut). */
    List<DecisionFinAnnee> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutDecision statut);

    Page<DecisionFinAnnee> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutDecision statut, Pageable pageable);

    /** Dernière décision validée de l'élève (toutes années confondues) - sert de garde-fou à la réinscription. */
    Optional<DecisionFinAnnee> findTopByEleveIdAndStatutOrderByDateValidationDesc(UUID eleveId, StatutDecision statut);

    /** Élèves validés (passage/redoublement) qui n'ont pas encore d'inscription pour l'année donnée - campagne de réinscription. */
    @Query("SELECT d FROM DecisionFinAnnee d JOIN FETCH d.eleve e LEFT JOIN FETCH d.niveauValide "
            + "WHERE d.statut = :statut AND d.typeDecision IN :types "
            + "AND NOT EXISTS (SELECT 1 FROM Inscription i WHERE i.eleve = e AND i.anneeScolaire.id = :anneeScolaireId)")
    List<DecisionFinAnnee> findAReinscrire(@Param("statut") StatutDecision statut,
                                             @Param("types") List<TypeDecision> types,
                                             @Param("anneeScolaireId") UUID anneeScolaireId);
}
