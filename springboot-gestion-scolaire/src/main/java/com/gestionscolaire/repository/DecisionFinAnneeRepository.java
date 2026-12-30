package com.gestionscolaire.repository;

import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.TypeDecision;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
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

    @EntityGraph(attributePaths = {"eleve", "niveauPropose"})
    List<DecisionFinAnnee> findByIdInAndEtablissementId(java.util.Collection<UUID> ids, UUID etablissementId);

    @EntityGraph(attributePaths = {"eleve", "niveauPropose", "niveauValide", "filiereValidee", "validePar"})
    @Query("SELECT d FROM DecisionFinAnnee d WHERE d.anneeScolaire.id = :annee AND d.etablissementId = :ecole ORDER BY d.eleve.nom, d.eleve.prenom, d.id")
    List<DecisionFinAnnee> deLAnnee(@Param("annee") UUID annee, @Param("ecole") UUID ecole);

    /** Élèves en attente de décision de l'administration (cf. règles de gestion : pas de bascule par défaut). */
    List<DecisionFinAnnee> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutDecision statut);

    Page<DecisionFinAnnee> findByAnneeScolaireIdAndStatut(UUID anneeScolaireId, StatutDecision statut, Pageable pageable);

    /** Dernière décision validée de l'élève (toutes années confondues) - sert de garde-fou à la réinscription. */
    Optional<DecisionFinAnnee> findTopByEleveIdAndStatutOrderByDateValidationDesc(UUID eleveId, StatutDecision statut);

    /** Élèves validés (passage/redoublement) qui n'ont pas encore d'inscription pour l'année donnée - campagne de réinscription. */
    @Query("SELECT d FROM DecisionFinAnnee d JOIN FETCH d.eleve e JOIN FETCH d.anneeScolaire LEFT JOIN FETCH d.niveauValide "
            + "WHERE d.etablissementId = :etablissementId AND d.statut = :statut AND d.typeDecision IN :types "
            + "AND NOT EXISTS (SELECT 1 FROM Inscription i WHERE i.eleve = e AND i.anneeScolaire.id = :anneeScolaireId)")
    List<DecisionFinAnnee> findAReinscrire(@Param("etablissementId") UUID etablissementId, @Param("statut") StatutDecision statut,
                                             @Param("types") List<TypeDecision> types,
                                             @Param("anneeScolaireId") UUID anneeScolaireId);

    /** (année, décision, nombre) des décisions validées. */
    @Query("SELECT d.anneeScolaire.id, d.typeDecision, COUNT(d) FROM DecisionFinAnnee d WHERE d.etablissementId = :ecole AND d.statut = com.gestionscolaire.model.enums.StatutDecision.VALIDEE GROUP BY d.anneeScolaire.id, d.typeDecision")
    List<Object[]> compterParAnnee(@Param("ecole") UUID ecole);
}
