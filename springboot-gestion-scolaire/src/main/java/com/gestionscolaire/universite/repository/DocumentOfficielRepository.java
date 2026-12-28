package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.DocumentOfficiel;
import com.gestionscolaire.universite.model.EtatDocument;
import com.gestionscolaire.universite.model.TypeDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentOfficielRepository extends JpaRepository<DocumentOfficiel, UUID> {

    Optional<DocumentOfficiel> findByCode(String code);

    Optional<DocumentOfficiel> findByEtablissementIdAndNumero(UUID etablissementId, String numero);

    List<DocumentOfficiel> findByEleveIdInAndEtat(Collection<UUID> eleveIds, EtatDocument etat);

    List<DocumentOfficiel> findByEtablissementIdAndNumeroStartingWithOrderByNumero(UUID etablissementId, String prefixe);

    @Query("SELECT DISTINCT YEAR(d.emisLe) FROM DocumentOfficiel d WHERE d.etablissementId = :etablissementId AND d.type = :type ORDER BY YEAR(d.emisLe) DESC")
    List<Integer> annees(UUID etablissementId, TypeDocument type);

    @Query("SELECT MAX(d.numero) FROM DocumentOfficiel d WHERE d.etablissementId = :etablissementId AND d.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);
}
