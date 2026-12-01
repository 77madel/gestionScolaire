package com.gestionscolaire.repository;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.enums.StatutCompte;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EnseignantRepository extends JpaRepository<Enseignant, UUID> {

    Optional<Enseignant> findByMatriculeEnseignant(String matriculeEnseignant);

    Optional<Enseignant> findByUtilisateurId(UUID utilisateurId);

    List<Enseignant> findByStatut(StatutCompte statut);

    List<Enseignant> findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(String nom, String prenom);

    Page<Enseignant> findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(String nom, String prenom, Pageable pageable);
}
