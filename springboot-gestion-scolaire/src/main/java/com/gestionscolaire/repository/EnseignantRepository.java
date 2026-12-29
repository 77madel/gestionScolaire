package com.gestionscolaire.repository;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.StatutCompte;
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
public interface EnseignantRepository extends JpaRepository<Enseignant, UUID> {

    Optional<Enseignant> findByMatriculeEnseignantAndEtablissementId(String matriculeEnseignant, UUID etablissementId);

    /** Deux établissements peuvent utiliser le même matricule : la recherche reste dans celui de la requête. */
    default Optional<Enseignant> findByMatriculeEnseignant(String matriculeEnseignant) {
        return findByMatriculeEnseignantAndEtablissementId(matriculeEnseignant, com.gestionscolaire.security.TenantContext.get());
    }

    boolean existsByMatriculeEnseignant(String matriculeEnseignant);

    Optional<Enseignant> findByUtilisateurId(UUID utilisateurId);

    List<Enseignant> findByStatut(StatutCompte statut);

    List<Enseignant> findByEtablissementId(UUID etablissementId);

    Page<Enseignant> findByEtablissementId(UUID etablissementId, Pageable pageable);

    @Query("SELECT e FROM Enseignant e WHERE e.etablissementId = :etablissementId "
            + "AND (LOWER(e.nom) LIKE LOWER(CONCAT('%', :motCle, '%')) OR LOWER(e.prenom) LIKE LOWER(CONCAT('%', :motCle, '%')))")
    List<Enseignant> rechercherParNom(@Param("etablissementId") UUID etablissementId, @Param("motCle") String motCle);

    @Query("SELECT e FROM Enseignant e WHERE e.etablissementId = :etablissementId "
            + "AND (LOWER(e.nom) LIKE LOWER(CONCAT('%', :motCle, '%')) OR LOWER(e.prenom) LIKE LOWER(CONCAT('%', :motCle, '%')))")
    Page<Enseignant> rechercherParNom(@Param("etablissementId") UUID etablissementId, @Param("motCle") String motCle, Pageable pageable);
}
