package com.gestionscolaire.universite.repository;

import com.gestionscolaire.model.JournalAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Lecture du journal d'une université : aucune écriture ni suppression ici (EF-SEC-07). */
public interface JournalRepository extends Repository<JournalAudit, UUID> {

    /** Le nom vient aussi des comptes supprimés, que le journal doit continuer à nommer. */
    interface Ligne {
        LocalDateTime getDate();

        String getAuteur();

        String getLogin();

        String getAction();

        String getObjet();

        String getAvant();

        String getApres();

        String getAdresse();
    }

    String FILTRE = " FROM journal_audit j LEFT JOIN utilisateur u ON u.id = j.utilisateur_id WHERE j.etablissement_id = :etablissement "
            + "AND j.date_action >= :du AND j.date_action < :au AND (:action = '' OR j.action = :action) AND (:recherche = '' "
            + "OR position(lower(:recherche) in lower(concat_ws(' ', u.prenom, u.nom, u.login, j.ancienne_valeur, j.nouvelle_valeur, j.adresse))) > 0)";

    @Query(value = "SELECT j.date_action AS date, concat_ws(' ', u.prenom, u.nom) AS auteur, u.login AS login, j.action AS action, j.entite_concernee AS objet, "
            + "j.ancienne_valeur AS avant, j.nouvelle_valeur AS apres, j.adresse AS adresse" + FILTRE + " ORDER BY j.date_action DESC, j.id",
            countQuery = "SELECT count(*)" + FILTRE, nativeQuery = true)
    Page<Ligne> chercher(@Param("etablissement") UUID etablissementId, @Param("du") LocalDateTime du, @Param("au") LocalDateTime au, @Param("action") String action,
                         @Param("recherche") String recherche, Pageable page);

    @Query("SELECT DISTINCT j.action FROM JournalAudit j WHERE j.etablissementId = :etablissement ORDER BY j.action")
    List<String> actions(@Param("etablissement") UUID etablissementId);

    boolean existsByEtablissementIdAndUtilisateurIdAndActionAndNouvelleValeurAndDateActionAfter(UUID etablissementId, UUID utilisateurId, String action, String nouvelleValeur, LocalDateTime date);
}
