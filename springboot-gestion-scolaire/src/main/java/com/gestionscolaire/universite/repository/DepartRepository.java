package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Depart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DepartRepository extends JpaRepository<Depart, UUID> {

    List<Depart> findByEtablissementIdOrderByDateEffetDescSaisiLeDesc(UUID etablissementId);

    List<Depart> findByEleveId(UUID eleveId);

    List<Depart> findByEleveIdInAndDateRetourIsNull(Collection<UUID> eleveIds);

    /** Étudiants absents que leur dossier commun compte encore comme actifs : les suspendus. */
    @Query("SELECT COUNT(d) FROM Depart d, Eleve e WHERE e.id = d.eleveId AND d.etablissementId = :etablissementId "
            + "AND d.dateRetour IS NULL AND e.statutScolarite = com.gestionscolaire.model.enums.StatutScolarite.ACTIF")
    long compterAbsentsActifs(UUID etablissementId);
}
