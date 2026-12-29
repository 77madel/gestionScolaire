package com.gestionscolaire.repository;

import com.gestionscolaire.model.BulletinMatiere;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface BulletinMatiereRepository extends JpaRepository<BulletinMatiere, UUID> {

    @EntityGraph(attributePaths = {"matiere"})
    List<BulletinMatiere> findByBulletinId(UUID bulletinId);

    @EntityGraph(attributePaths = {"matiere"})
    List<BulletinMatiere> findByBulletinIdIn(Collection<UUID> bulletins);

    @EntityGraph(attributePaths = {"matiere", "bulletin.eleve", "bulletin.classe"})
    List<BulletinMatiere> findByIdIn(Collection<UUID> ids);
}
