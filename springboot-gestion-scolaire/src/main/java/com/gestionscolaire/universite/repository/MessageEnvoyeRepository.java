package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.MessageEnvoye;
import com.gestionscolaire.universite.model.CanalMessage;
import com.gestionscolaire.universite.model.StatutMessage;
import com.gestionscolaire.universite.model.TypeMessage;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageEnvoyeRepository extends JpaRepository<MessageEnvoye, UUID> {

    /** Universités qui ont un message à envoyer maintenant. */
    @Query("SELECT DISTINCT m.etablissementId FROM MessageEnvoye m WHERE m.statut = com.gestionscolaire.universite.model.StatutMessage.EN_ATTENTE AND m.prochainLe <= :maintenant")
    List<UUID> etablissementsEnAttente(LocalDateTime maintenant);

    @Query("""
            SELECT m.id FROM MessageEnvoye m WHERE m.etablissementId = :etablissementId
              AND m.statut = com.gestionscolaire.universite.model.StatutMessage.EN_ATTENTE AND m.prochainLe <= :maintenant ORDER BY m.prochainLe
            """)
    List<UUID> enAttente(UUID etablissementId, LocalDateTime maintenant, Limit limite);

    /** Vide si un autre serveur l'envoie déjà, ou s'il n'est plus à envoyer. */
    @Query(value = "SELECT * FROM univ_message WHERE id = :id AND statut = 'EN_ATTENTE' FOR UPDATE SKIP LOCKED", nativeQuery = true)
    Optional<MessageEnvoye> prendre(UUID id);

    /** Attend la fin d'un envoi en cours sur ces messages. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MessageEnvoye m WHERE m.etablissementId = :etablissementId AND m.id IN :ids")
    List<MessageEnvoye> verrouiller(UUID etablissementId, Collection<UUID> ids);

    @Query("""
            SELECT COALESCE(SUM(m.segments), 0) FROM MessageEnvoye m WHERE m.etablissementId = :etablissementId AND m.canal = com.gestionscolaire.universite.model.CanalMessage.SMS
              AND m.statut = com.gestionscolaire.universite.model.StatutMessage.ENVOYE AND m.envoyeLe >= :depuis
            """)
    long smsEnvoyes(UUID etablissementId, LocalDateTime depuis);

    @Query("""
            SELECT COALESCE(SUM(m.segments), 0) FROM MessageEnvoye m WHERE m.etablissementId = :etablissementId AND m.canal = com.gestionscolaire.universite.model.CanalMessage.SMS
              AND m.statut = com.gestionscolaire.universite.model.StatutMessage.EN_ATTENTE
            """)
    long smsEnAttente(UUID etablissementId);

    /** formations : ignorées si le compte n'est pas limité. */
    @Query("""
            SELECT m FROM MessageEnvoye m WHERE m.etablissementId = :etablissementId AND (:limite = FALSE OR m.formationId IN :formations)
              AND (:statut IS NULL OR m.statut = :statut) AND (:canal IS NULL OR m.canal = :canal) AND (:type IS NULL OR m.type = :type)
              AND (:annonceId IS NULL OR m.annonceId = :annonceId)
              AND (:motif = '' OR LOWER(m.destinataire) LIKE CONCAT('%', :motif, '%') OR LOWER(COALESCE(m.adresse, '')) LIKE CONCAT('%', :motif, '%'))
            """)
    Page<MessageEnvoye> chercher(UUID etablissementId, boolean limite, Collection<UUID> formations, StatutMessage statut, CanalMessage canal, TypeMessage type, UUID annonceId, String motif,
                                 Pageable page);

    /** Par annonce et par statut. */
    @Query("SELECT m.annonceId, m.statut, COUNT(m) FROM MessageEnvoye m WHERE m.annonceId IN :annonces GROUP BY m.annonceId, m.statut")
    List<Object[]> compter(Collection<UUID> annonces);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE MessageEnvoye m SET m.statut = com.gestionscolaire.universite.model.StatutMessage.ANNULE, m.prochainLe = NULL WHERE m.annonceId = :annonceId AND m.statut <> com.gestionscolaire.universite.model.StatutMessage.ENVOYE")
    void annuler(UUID annonceId);

    /** Un code jamais parti ne reste pas en clair. */
    @Modifying
    @Query("UPDATE MessageEnvoye m SET m.secret = NULL WHERE m.secret IS NOT NULL AND m.creeLe < :avant")
    void oublierLesCodes(LocalDateTime avant);
}
