package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CompteEnquete;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CompteEnqueteRepository extends JpaRepository<CompteEnquete, UUID> {

    List<CompteEnquete> findByEnqueteId(UUID enqueteId);

    boolean existsByEnqueteId(UUID enqueteId);

    @Modifying
    @Query(value = """
            INSERT INTO univ_enquete_compte (etablissement_id, enquete_id, ec_code, enseignant_id, question, note, nombre)
            VALUES (:etablissementId, :enqueteId, :ecCode, :enseignantId, :question, :note, 1)
            ON CONFLICT ON CONSTRAINT uq_univ_enquete_compte DO UPDATE SET nombre = univ_enquete_compte.nombre + 1
            """, nativeQuery = true)
    void compter(UUID etablissementId, UUID enqueteId, String ecCode, UUID enseignantId, int question, int note);

    /** Récrit tous les nombres du cours : la base ne garde pas la trace de ceux qui viennent d'une même réponse. */
    @Modifying
    @Query(value = "UPDATE univ_enquete_compte SET nombre = nombre WHERE enquete_id = :enqueteId AND ec_code = :ecCode AND enseignant_id = :enseignantId", nativeQuery = true)
    void brouiller(UUID enqueteId, String ecCode, UUID enseignantId);
}
