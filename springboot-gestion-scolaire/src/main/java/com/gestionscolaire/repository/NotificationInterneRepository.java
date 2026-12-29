package com.gestionscolaire.repository;

import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface NotificationInterneRepository extends JpaRepository<NotificationInterne, UUID> {

    /** type=null -> tous les types ; nonLues=true -> uniquement non lues, sinon toutes. */
    @Query(value = "SELECT n FROM NotificationInterne n WHERE n.destinataire.id = :destinataireId "
            + "AND (:type IS NULL OR n.type = :type) "
            + "AND (:nonLues = false OR n.lue = false) "
            + "ORDER BY n.dateCreation DESC",
            countQuery = "SELECT COUNT(n) FROM NotificationInterne n WHERE n.destinataire.id = :destinataireId "
            + "AND (:type IS NULL OR n.type = :type) "
            + "AND (:nonLues = false OR n.lue = false)")
    Page<NotificationInterne> findMesNotifications(@Param("destinataireId") UUID destinataireId,
                                                    @Param("type") TypeNotificationInterne type,
                                                    @Param("nonLues") boolean nonLues,
                                                    Pageable pageable);

    long countByDestinataireIdAndLueFalse(UUID destinataireId);

    java.util.Optional<NotificationInterne> findFirstByDestinataireIdAndTitreAndLueFalseOrderByDateCreationDesc(UUID destinataireId, String titre);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE NotificationInterne n SET n.lue = true WHERE n.destinataire.id = :destinataireId AND n.lue = false")
    void marquerToutLu(@Param("destinataireId") UUID destinataireId);

    void deleteByTypeAndReferenceId(TypeNotificationInterne type, UUID referenceId);
}
