package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.SessionOuverte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface SessionOuverteRepository extends JpaRepository<SessionOuverte, UUID> {

    /** Appareil et adresse absents : session ouverte avant leur relevé. */
    interface Ligne {
        UUID getId();

        String getNom();

        String getPrenom();

        String getLogin();

        String getRole();

        LocalDateTime getOuverteLe();

        String getAdresse();

        String getAppareil();
    }

    /** Un compte est connecté tant que son jeton de rafraîchissement est valable et n'a pas été révoqué. */
    @Query(value = "SELECT u.id AS id, u.nom AS nom, u.prenom AS prenom, u.login AS login, u.role AS role, COALESCE(s.ouverte_le, u.derniere_connexion) AS ouverteLe, "
            + "s.adresse AS adresse, s.appareil AS appareil FROM utilisateur u LEFT JOIN univ_session s ON s.utilisateur_id = u.id AND s.session_id = u.session_id "
            + "WHERE u.etablissement_id = :etablissement AND NOT u.supprime AND u.session_id IS NOT NULL "
            + "AND EXISTS (SELECT 1 FROM refresh_token r WHERE r.utilisateur_id = u.id AND NOT r.revoque AND r.date_expiration > :maintenant) "
            + "ORDER BY COALESCE(s.ouverte_le, u.derniere_connexion) DESC", nativeQuery = true)
    List<Ligne> ouvertes(@Param("etablissement") UUID etablissementId, @Param("maintenant") LocalDateTime maintenant);
}
