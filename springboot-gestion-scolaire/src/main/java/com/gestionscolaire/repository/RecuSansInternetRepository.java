package com.gestionscolaire.repository;

import com.gestionscolaire.model.RecuSansInternet;
import com.gestionscolaire.model.enums.StatutRecuSansInternet;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecuSansInternetRepository extends JpaRepository<RecuSansInternet, UUID> {

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RecuSansInternet r WHERE r.id = :id")
    Optional<RecuSansInternet> verrouiller(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"poste", "saisiPar"})
    List<RecuSansInternet> findByEtablissementIdAndStatutOrderBySaisiLe(UUID etablissementId, StatutRecuSansInternet statut);

    boolean existsByPosteIdAndNumero(UUID posteId, int numero);

    @Query("SELECT r.poste.id, r.numero FROM RecuSansInternet r WHERE r.etablissementId = :etablissementId")
    List<Object[]> numerosRecus(@Param("etablissementId") UUID etablissementId);
}
