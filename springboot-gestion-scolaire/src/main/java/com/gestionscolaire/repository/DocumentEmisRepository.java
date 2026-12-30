package com.gestionscolaire.repository;

import com.gestionscolaire.model.DocumentEmis;
import com.gestionscolaire.model.enums.TypeDocumentScolaire;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentEmisRepository extends JpaRepository<DocumentEmis, UUID> {

    @EntityGraph(attributePaths = {"emisPar", "annulePar"})
    @Query("SELECT d FROM DocumentEmis d WHERE d.etablissementId = :etablissementId AND (:type IS NULL OR d.type = :type) "
            + "AND (UPPER(d.objet) LIKE CONCAT('%', :mot, '%') OR UPPER(d.numero) LIKE CONCAT('%', :mot, '%')) ORDER BY d.emisLe DESC")
    Page<DocumentEmis> chercher(@Param("etablissementId") UUID etablissementId, @Param("type") TypeDocumentScolaire type, @Param("mot") String mot, Pageable page);

    @EntityGraph(attributePaths = {"emisPar", "annulePar"})
    List<DocumentEmis> findByEleveIdOrderByEmisLeDesc(UUID eleveId);

    Optional<DocumentEmis> findByCodeVerification(String codeVerification);

    @Query("SELECT d.eleveId, COUNT(d) FROM DocumentEmis d WHERE d.eleveId IN :eleveIds GROUP BY d.eleveId")
    List<Object[]> compterParEleve(@Param("eleveIds") Collection<UUID> eleveIds);

    /** Réserve le numéro suivant ; un échec de la délivrance le rend. */
    @Query(value = "INSERT INTO compteur_document (etablissement_id, prefixe, annee, dernier) VALUES (:etablissementId, :prefixe, :annee, 1) "
            + "ON CONFLICT (etablissement_id, prefixe, annee) DO UPDATE SET dernier = compteur_document.dernier + 1 RETURNING dernier", nativeQuery = true)
    long numeroSuivant(@Param("etablissementId") UUID etablissementId, @Param("prefixe") String prefixe, @Param("annee") int annee);
}
