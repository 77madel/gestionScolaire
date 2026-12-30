package com.gestionscolaire.repository;

import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.enums.MotifSortie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SortieEleveRepository extends JpaRepository<SortieEleve, UUID> {

    Optional<SortieEleve> findByEleveId(UUID eleveId);

    /** mot sans accents, en majuscules : nom, prénom ou matricule. */
    @EntityGraph(attributePaths = "eleve")
    @Query("SELECT s FROM SortieEleve s WHERE s.etablissementId = :etablissementId AND (:motif IS NULL OR s.motif = :motif) "
            + "AND (s.eleve.nomRecherche LIKE CONCAT('%', :mot, '%') OR UPPER(s.eleve.matricule) LIKE CONCAT('%', :mot, '%')) ORDER BY s.dateSortie DESC, s.id")
    Page<SortieEleve> chercher(@Param("etablissementId") UUID etablissementId, @Param("mot") String mot, @Param("motif") MotifSortie motif, Pageable page);

    @EntityGraph(attributePaths = "eleve")
    java.util.List<SortieEleve> findByEtablissementId(UUID etablissementId);
}
