package com.gestionscolaire.repository;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EleveRepository extends JpaRepository<Eleve, UUID> {

    Optional<Eleve> findByMatriculeAndEtablissementId(String matricule, UUID etablissementId);

    /** Deux établissements peuvent utiliser le même matricule : la recherche reste dans celui de la requête. */
    default Optional<Eleve> findByMatricule(String matricule) {
        return findByMatriculeAndEtablissementId(matricule, com.gestionscolaire.security.TenantContext.get());
    }

    /** Résout le dossier élève lié à un compte de connexion - cf. COM-03. */
    Optional<Eleve> findByUtilisateurId(UUID utilisateurId);

    boolean existsByMatricule(String matricule);

    List<Eleve> findByEtablissementIdAndNomIgnoreCaseAndPrenomIgnoreCaseAndDateNaissance(
            UUID etablissementId, String nom, String prenom, LocalDate dateNaissance);

    /** Un matricule n'est jamais réutilisé, même celui d'un élève supprimé. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM eleve WHERE matricule = :matricule)", nativeQuery = true)
    boolean matriculeDejaDonne(@Param("matricule") String matricule);

    /** Dernier numéro donné cette année, élèves supprimés compris. */
    @Query(value = "SELECT coalesce(max(substring(matricule from 6)::bigint), 0) FROM eleve WHERE matricule ~ ('^' || :annee || '-[0-9]{5,9}$')", nativeQuery = true)
    long dernierNumero(@Param("annee") String annee);

    /** Une création de matricule à la fois ; libéré à la fin de la transaction. */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtext('matricule-eleve'))", nativeQuery = true)
    Integer verrouillerMatricules();

    List<Eleve> findByStatutScolarite(StatutScolarite statutScolarite);

    Page<Eleve> findByStatutScolarite(StatutScolarite statutScolarite, Pageable pageable);

    List<Eleve> findByStatutDossier(StatutDossier statutDossier);


    List<Eleve> findByEtablissementId(UUID etablissementId);

    Page<Eleve> findByEtablissementId(UUID etablissementId, Pageable pageable);

    List<Eleve> findByEtablissementIdAndStatutScolarite(UUID etablissementId, StatutScolarite statutScolarite);

    Page<Eleve> findByEtablissementIdAndStatutScolarite(UUID etablissementId, StatutScolarite statutScolarite, Pageable pageable);

    @Query("SELECT e FROM Eleve e WHERE e.etablissementId = :etablissementId "
            + "AND (e.nomRecherche LIKE CONCAT('%', :motCle, '%') OR UPPER(e.matricule) LIKE CONCAT('%', :motCle, '%') "
            + "OR UPPER(e.matriculeOfficiel) LIKE CONCAT('%', :motCle, '%'))")
    List<Eleve> chercher(@Param("etablissementId") UUID etablissementId, @Param("motCle") String motCle);

    @Query("SELECT e FROM Eleve e WHERE e.etablissementId = :etablissementId "
            + "AND (e.nomRecherche LIKE CONCAT('%', :motCle, '%') OR UPPER(e.matricule) LIKE CONCAT('%', :motCle, '%') "
            + "OR UPPER(e.matriculeOfficiel) LIKE CONCAT('%', :motCle, '%'))")
    Page<Eleve> chercher(@Param("etablissementId") UUID etablissementId, @Param("motCle") String motCle, Pageable pageable);

    /**
     * Requête native délibérée : @SQLRestriction("supprime = false") sur Eleve ne s'applique
     * qu'aux requêtes JPQL/dérivées, jamais au SQL natif - c'est ce qui permet de lister
     * précisément les élèves soft-supprimés sans toucher aux 13 autres finders de ce repository.
     */
    @Query(value = "SELECT * FROM eleve WHERE supprime = true AND etablissement_id = :etablissementId", nativeQuery = true)
    List<Eleve> findSupprimes(@Param("etablissementId") UUID etablissementId);

    /** Même logique que findSupprimes() : UPDATE natif pour contourner @SQLRestriction. */
    @Modifying
    @Query(value = "UPDATE eleve SET supprime = false, date_suppression = null WHERE id = :id AND etablissement_id = :etablissementId", nativeQuery = true)
    int restaurer(@Param("id") UUID id, @Param("etablissementId") UUID etablissementId);

    /**
     * Élèves inscrits (année active) dans une classe où l'enseignant a une affectation - "ses
     * élèves" au sens de la matrice de rôles, pas tous les élèves de l'établissement.
     */
    @Query(value = "SELECT e FROM Eleve e WHERE e.id IN (SELECT i.eleve.id FROM Inscription i WHERE i.anneeScolaire.id = :anneeScolaireId "
            + "AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) "
            + "AND i.eleve.etablissementId = :etablissementId "
            + "AND i.classe.id IN (SELECT a.classe.id FROM AffectationEnseignant a "
            + "WHERE a.enseignant.id = :enseignantId AND a.anneeScolaire.id = :anneeScolaireId))",
            countQuery = "SELECT COUNT(DISTINCT i.eleve) FROM Inscription i WHERE i.anneeScolaire.id = :anneeScolaireId "
            + "AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) "
            + "AND i.eleve.etablissementId = :etablissementId "
            + "AND i.classe.id IN (SELECT a.classe.id FROM AffectationEnseignant a "
            + "WHERE a.enseignant.id = :enseignantId AND a.anneeScolaire.id = :anneeScolaireId)")
    Page<Eleve> findParEnseignantAffecte(@Param("enseignantId") UUID enseignantId,
            @Param("anneeScolaireId") UUID anneeScolaireId, @Param("etablissementId") UUID etablissementId,
            Pageable pageable);

    /** Vrai si cet élève est inscrit (année active) dans une classe où l'enseignant a une affectation. */
    @Query("SELECT COUNT(i) > 0 FROM Inscription i WHERE i.eleve.id = :eleveId "
            + "AND i.anneeScolaire.id = :anneeScolaireId AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE) "
            + "AND i.classe.id IN (SELECT a.classe.id FROM AffectationEnseignant a "
            + "WHERE a.enseignant.id = :enseignantId AND a.anneeScolaire.id = :anneeScolaireId)")
    boolean existsInscritDansClasseEnseignant(@Param("eleveId") UUID eleveId,
            @Param("enseignantId") UUID enseignantId, @Param("anneeScolaireId") UUID anneeScolaireId);
}
