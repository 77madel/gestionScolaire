package com.gestionscolaire.repository;

import com.gestionscolaire.model.LettreAvertissement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface LettreAvertissementRepository extends JpaRepository<LettreAvertissement, UUID> {

    List<LettreAvertissement> findByEleveIdOrderByDateGenerationDesc(UUID eleveId);

    @Query("SELECT DISTINCT l.eleve.id FROM LettreAvertissement l WHERE l.etablissementId = :etablissementId AND l.dateGeneration >= :depuis")
    Set<UUID> elevesAvertisDepuis(@Param("etablissementId") UUID etablissementId, @Param("depuis") LocalDateTime depuis);
}
