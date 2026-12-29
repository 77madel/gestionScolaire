package com.gestionscolaire.repository;

import com.gestionscolaire.model.MessageFamille;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

public interface MessageFamilleRepository extends JpaRepository<MessageFamille, UUID> {

    @Query("SELECT DISTINCT m.etablissementId FROM MessageFamille m WHERE m.statut = com.gestionscolaire.model.enums.StatutMessageFamille.EN_ATTENTE AND m.prevuLe <= :maintenant")
    List<UUID> ecolesEnAttente(LocalDateTime maintenant);

    @Query("SELECT m.id FROM MessageFamille m WHERE m.etablissementId = :etablissementId AND m.statut = com.gestionscolaire.model.enums.StatutMessageFamille.EN_ATTENTE "
            + "AND m.prevuLe <= :maintenant ORDER BY m.prevuLe, m.id")
    List<UUID> enAttente(UUID etablissementId, LocalDateTime maintenant, Limit limite);

    /** Pris par un seul envoi à la fois. */
    @Query(value = "SELECT * FROM message_famille WHERE id = :id AND statut = 'EN_ATTENTE' FOR UPDATE SKIP LOCKED", nativeQuery = true)
    Optional<MessageFamille> prendre(UUID id);

    /** Les autres SMS qui attendent pour la même personne : ils peuvent partir ensemble. */
    @Query(value = "SELECT * FROM message_famille WHERE tuteur_id = :tuteurId AND adresse = :adresse AND id <> :sauf AND statut = 'EN_ATTENTE' AND canal = 'SMS' AND tentatives = 0 "
            + "AND prevu_le <= :maintenant ORDER BY prevu_le, id FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<MessageFamille> aGrouper(UUID tuteurId, String adresse, UUID sauf, LocalDateTime maintenant);

    @Query("SELECT COALESCE(SUM(m.cout), 0) FROM MessageFamille m WHERE m.etablissementId = :etablissementId AND m.envoyeLe >= :debut")
    BigDecimal depense(UUID etablissementId, LocalDateTime debut);

    /** Messages WhatsApp partis mais pas arrivés, qu'aucun autre message ne remplace. */
    @Query("SELECT m FROM MessageFamille m WHERE m.etablissementId = :etablissementId AND m.canal = com.gestionscolaire.model.enums.CanalMessageFamille.WHATSAPP "
            + "AND m.statut = com.gestionscolaire.model.enums.StatutMessageFamille.ENVOYE AND m.variables IS NOT NULL AND m.envoyeLe BETWEEN :depuis AND :avant "
            + "AND NOT EXISTS (SELECT 1 FROM MessageFamille r WHERE r.origineId = m.id)")
    List<MessageFamille> nonArrives(UUID etablissementId, LocalDateTime depuis, LocalDateTime avant);

    /** Messages qui remettent ces bulletins, du plus ancien au plus récent. */
    @Query("SELECT m FROM MessageFamille m WHERE m.bulletinId IN :bulletins AND m.type = com.gestionscolaire.model.enums.TypeMessageFamille.BULLETIN ORDER BY m.creeLe, m.id")
    List<MessageFamille> desBulletins(Collection<UUID> bulletins);

    boolean existsByOrigineId(UUID origineId);

    Optional<MessageFamille> findByReference(String reference);

    @Query("SELECT m.statut FROM MessageFamille m WHERE m.tuteur.id = :tuteurId AND m.canal = com.gestionscolaire.model.enums.CanalMessageFamille.SMS AND m.adresse = :adresse "
            + "AND m.statut IN (com.gestionscolaire.model.enums.StatutMessageFamille.ENVOYE, com.gestionscolaire.model.enums.StatutMessageFamille.DELIVRE, com.gestionscolaire.model.enums.StatutMessageFamille.ECHEC) ORDER BY m.creeLe DESC")
    List<StatutMessageFamille> derniersSms(UUID tuteurId, String adresse, Limit limite);

    boolean existsByEtablissementIdAndCanalAndStatutAndEnvoyeLeAfter(UUID etablissementId, CanalMessageFamille canal, StatutMessageFamille statut, LocalDateTime depuis);

    /** Historique de l'école ; chaque filtre peut être vide. */
    @EntityGraph(attributePaths = {"tuteur", "utilisateur", "eleve"})
    @Query("SELECT m FROM MessageFamille m LEFT JOIN m.tuteur t LEFT JOIN m.utilisateur u LEFT JOIN m.eleve e WHERE m.etablissementId = :etablissementId "
            + "AND m.type IN :types AND (:canal IS NULL OR m.canal = :canal) AND (:statut IS NULL OR m.statut = :statut) AND (:annonceId IS NULL OR m.annonceId = :annonceId) "
            + "AND (:q = '' OR LOWER(CONCAT(COALESCE(t.prenom, u.prenom, ''), ' ', COALESCE(t.nom, u.nom, ''))) LIKE LOWER(CONCAT('%', :q, '%')) OR m.adresse LIKE CONCAT('%', :q, '%') "
            + "OR LOWER(CONCAT(COALESCE(e.prenom, ''), ' ', COALESCE(e.nom, ''))) LIKE LOWER(CONCAT('%', :q, '%')))")
    Page<MessageFamille> historique(UUID etablissementId, Collection<TypeMessageFamille> types, CanalMessageFamille canal, StatutMessageFamille statut, UUID annonceId, String q, Pageable page);

    /** Ce que l'école a écrit à ce parent ; un même message sur deux chemins n'est montré qu'une fois. */
    @EntityGraph(attributePaths = "eleve")
    @Query("SELECT m FROM MessageFamille m WHERE m.tuteur.utilisateur.id = :utilisateurId AND m.canal = com.gestionscolaire.model.enums.CanalMessageFamille.APPLICATION")
    Page<MessageFamille> duParent(UUID utilisateurId, Pageable page);

    /** (annonce, statut, nombre) */
    @Query("SELECT m.annonceId, m.statut, COUNT(m) FROM MessageFamille m WHERE m.annonceId IN :annonces AND m.canal <> com.gestionscolaire.model.enums.CanalMessageFamille.APPLICATION GROUP BY m.annonceId, m.statut")
    List<Object[]> suiviDesAnnonces(Collection<UUID> annonces);

    /** (canal, statut, nombre, coût) */
    @Query("SELECT m.canal, m.statut, COUNT(m), SUM(m.cout) FROM MessageFamille m WHERE m.etablissementId = :etablissementId AND m.creeLe >= :debut GROUP BY m.canal, m.statut")
    List<Object[]> bilan(UUID etablissementId, LocalDateTime debut);
}
