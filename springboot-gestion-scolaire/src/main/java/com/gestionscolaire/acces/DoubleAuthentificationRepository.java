package com.gestionscolaire.acces;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoubleAuthentificationRepository extends JpaRepository<DoubleAuthentification, UUID> {

    List<DoubleAuthentification> findByEtablissementId(UUID etablissementId);

    /** Une vérification à la fois par compte : deux essais simultanés ne trompent ni le compteur ni l'usage unique du code. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DoubleAuthentification d WHERE d.utilisateurId = :id")
    Optional<DoubleAuthentification> verrouiller(@Param("id") UUID utilisateurId);
}
