package com.gestionscolaire.repository;

import com.gestionscolaire.model.Notification;
import com.gestionscolaire.model.enums.StatutRemise;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByDestinataireIdOrderByDateEnvoiDesc(UUID destinataireId);

    Page<Notification> findByDestinataireId(UUID destinataireId, Pageable pageable);

    List<Notification> findByStatutRemise(StatutRemise statutRemise);
}
