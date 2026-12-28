package com.gestionscolaire.universite.repository;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.universite.model.LimiteCompte;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface LimiteCompteRepository extends JpaRepository<LimiteCompte, UUID> {

    List<LimiteCompte> findByUtilisateurId(UUID utilisateurId);

    List<LimiteCompte> findByEtablissementId(UUID etablissementId);

    boolean existsByUtilisateurId(UUID utilisateurId);

    boolean existsByUniteId(UUID uniteId);

    boolean existsByFormationId(UUID formationId);

    /** Formations du compte : les siennes, et celles de ses unités et de leurs départements. */
    @Query("SELECT f.id FROM Formation f JOIN Unite u ON u.id = f.uniteId WHERE EXISTS (SELECT 1 FROM LimiteCompte l WHERE l.utilisateurId = :utilisateurId "
            + "AND (l.formationId = f.id OR l.uniteId = u.id OR l.uniteId = u.parentId))")
    Set<UUID> formations(UUID utilisateurId);

    @Query("SELECT DISTINCT i.eleveId FROM InscriptionUniversitaire i WHERE i.formationId IN :formations")
    Set<UUID> eleves(Collection<UUID> formations);

    @Query(value = "SELECT s.seance_id FROM univ_seance_groupe s JOIN univ_groupe g ON g.id = s.groupe_id WHERE g.formation_id IN (:formations)", nativeQuery = true)
    Set<UUID> seances(Collection<UUID> formations);

    /** Vrai si l'un de ces identifiants désigne un enregistrement qui ne dépend d'aucune des formations données. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM univ_localisation WHERE id = ANY(CAST(:ids AS uuid[])) GROUP BY id "
            + "HAVING NOT bool_or(formation_id = ANY(CAST(:formations AS uuid[]))))", nativeQuery = true)
    boolean ailleurs(String ids, String formations);

    @Query("SELECT e FROM Eleve e WHERE e.etablissementId = :etablissementId AND (:statut IS NULL OR e.statutScolarite = :statut) "
            + "AND (LOWER(e.nom) LIKE LOWER(CONCAT('%', :motCle, '%')) OR LOWER(e.prenom) LIKE LOWER(CONCAT('%', :motCle, '%'))) "
            + "AND e.id IN (SELECT i.eleveId FROM InscriptionUniversitaire i WHERE i.formationId IN :formations)")
    Page<Eleve> etudiants(UUID etablissementId, Collection<UUID> formations, StatutScolarite statut, String motCle, Pageable pageable);
}
