package com.gestionscolaire.repository;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EleveRepository extends JpaRepository<Eleve, UUID> {

    Optional<Eleve> findByMatricule(String matricule);

    /** Résout le dossier élève lié à un compte de connexion - cf. COM-03. */
    Optional<Eleve> findByUtilisateurId(UUID utilisateurId);

    boolean existsByMatricule(String matricule);

    List<Eleve> findByStatutScolarite(StatutScolarite statutScolarite);

    Page<Eleve> findByStatutScolarite(StatutScolarite statutScolarite, Pageable pageable);

    List<Eleve> findByStatutDossier(StatutDossier statutDossier);

    /** Détection de doublons (nom, prénom, date de naissance) avant validation - cf. INS-05. */
    List<Eleve> findByNomIgnoreCaseAndPrenomIgnoreCaseAndDateNaissance(String nom, String prenom, LocalDate dateNaissance);

    List<Eleve> findByEtablissementIdAndNomIgnoreCaseAndPrenomIgnoreCaseAndDateNaissance(
            UUID etablissementId, String nom, String prenom, LocalDate dateNaissance);

    List<Eleve> findByEtablissementId(UUID etablissementId);

    Page<Eleve> findByEtablissementId(UUID etablissementId, Pageable pageable);

    List<Eleve> findByEtablissementIdAndStatutScolarite(UUID etablissementId, StatutScolarite statutScolarite);

    Page<Eleve> findByEtablissementIdAndStatutScolarite(UUID etablissementId, StatutScolarite statutScolarite, Pageable pageable);

    @Query("SELECT e FROM Eleve e WHERE e.etablissementId = :etablissementId "
            + "AND (LOWER(e.nom) LIKE LOWER(CONCAT('%', :motCle, '%')) OR LOWER(e.prenom) LIKE LOWER(CONCAT('%', :motCle, '%')))")
    List<Eleve> rechercherParNom(@Param("etablissementId") UUID etablissementId, @Param("motCle") String motCle);

    @Query("SELECT e FROM Eleve e WHERE e.etablissementId = :etablissementId "
            + "AND (LOWER(e.nom) LIKE LOWER(CONCAT('%', :motCle, '%')) OR LOWER(e.prenom) LIKE LOWER(CONCAT('%', :motCle, '%')))")
    Page<Eleve> rechercherParNom(@Param("etablissementId") UUID etablissementId, @Param("motCle") String motCle, Pageable pageable);
}
