package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CommentaireEnquete;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CommentaireEnqueteRepository extends JpaRepository<CommentaireEnquete, UUID> {

    List<CommentaireEnquete> findByEnqueteIdOrderByTexteAsc(UUID enqueteId);

    /** Comme pour les nombres : tous les commentaires du cours sont récrits à chaque réponse. */
    @Modifying
    @Query(value = "UPDATE univ_enquete_commentaire SET texte = texte WHERE enquete_id = :enqueteId AND ec_code = :ecCode AND enseignant_id = :enseignantId", nativeQuery = true)
    void brouiller(UUID enqueteId, String ecCode, UUID enseignantId);
}
