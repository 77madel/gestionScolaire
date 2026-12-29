package com.gestionscolaire.repository;

import com.gestionscolaire.model.DiffusionBulletin;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiffusionBulletinRepository extends JpaRepository<DiffusionBulletin, UUID> {

    Optional<DiffusionBulletin> findByBulletinIdAndTuteurId(UUID bulletin, UUID tuteur);

    List<DiffusionBulletin> findByBulletinIdIn(Collection<UUID> bulletins);

    /** L'école de ce lien : la page publique ne la connaît pas encore. */
    @Query("SELECT d.etablissementId FROM DiffusionBulletin d WHERE d.jetonHash = :hash")
    Optional<UUID> ecoleDuLien(@Param("hash") String hash);

    /** Une demande à la fois par lien : le nombre d'essais ne peut pas être contourné. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"bulletin.eleve", "bulletin.periode", "tuteur"})
    Optional<DiffusionBulletin> findByJetonHash(String hash);
}
