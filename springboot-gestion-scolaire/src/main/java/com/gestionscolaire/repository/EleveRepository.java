package com.gestionscolaire.repository;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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

    List<Eleve> findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(String nom, String prenom);

    Page<Eleve> findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(String nom, String prenom, Pageable pageable);
}
