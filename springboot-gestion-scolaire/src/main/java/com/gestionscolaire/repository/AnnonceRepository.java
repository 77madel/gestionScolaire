package com.gestionscolaire.repository;

import com.gestionscolaire.model.Annonce;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface AnnonceRepository extends JpaRepository<Annonce, UUID> {

    @EntityGraph(attributePaths = {"expediteur", "classe", "niveau"})
    Page<Annonce> findAllByOrderByDateEnvoiDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"expediteur", "classe", "niveau"})
    Page<Annonce> findByEtablissementIdOrderByDateEnvoiDesc(UUID etablissementId, Pageable pageable);
}
