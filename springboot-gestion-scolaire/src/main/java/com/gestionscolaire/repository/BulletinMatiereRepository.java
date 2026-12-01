package com.gestionscolaire.repository;

import com.gestionscolaire.model.BulletinMatiere;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BulletinMatiereRepository extends JpaRepository<BulletinMatiere, UUID> {

    List<BulletinMatiere> findByBulletinId(UUID bulletinId);
}
