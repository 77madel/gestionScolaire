package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Exemplaire;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExemplaireRepository extends JpaRepository<Exemplaire, UUID> {

    List<Exemplaire> findByOuvrageIdInOrderByCode(Collection<UUID> ouvrageIds);

    Optional<Exemplaire> findByEtablissementIdAndCodeIgnoreCase(UUID etablissementId, String code);

    @Query("SELECT MAX(x.code) FROM Exemplaire x WHERE x.etablissementId = :etablissementId AND x.code LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
