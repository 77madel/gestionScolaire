package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.DoubleAuthentification;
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

    /** Comptes membres ou présidents d'un jury d'une année qui n'est pas clôturée. */
    @Query(value = "SELECT m.utilisateur_id FROM univ_jury_membre m JOIN univ_jury j ON j.id = m.jury_id JOIN univ_annee a ON a.annee_id = j.annee_id "
            + "WHERE j.etablissement_id = :etablissement AND a.etat <> 'CLOTUREE' "
            + "UNION SELECT j.president_id FROM univ_jury j JOIN univ_annee a ON a.annee_id = j.annee_id "
            + "WHERE j.etablissement_id = :etablissement AND a.etat <> 'CLOTUREE' AND j.president_id IS NOT NULL", nativeQuery = true)
    List<UUID> membresDeJury(@Param("etablissement") UUID etablissementId);
}
