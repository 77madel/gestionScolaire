package com.gestionscolaire.universite.repository;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

/** Recherche d'un lecteur au guichet, par son nom ou son matricule. */
public interface LecteurRepository extends Repository<Eleve, UUID> {

    @Query("SELECT e FROM Eleve e WHERE e.etablissementId = :etablissementId AND (LOWER(CONCAT(e.prenom, ' ', e.nom, ' ', e.prenom)) LIKE :motif ESCAPE '!' OR LOWER(e.matricule) LIKE :motif ESCAPE '!') "
            + "ORDER BY e.nom, e.prenom, e.matricule")
    List<Eleve> etudiants(UUID etablissementId, String motif, Limit limite);

    @Query("SELECT e FROM Enseignant e WHERE e.etablissementId = :etablissementId AND (LOWER(CONCAT(e.prenom, ' ', e.nom, ' ', e.prenom)) LIKE :motif ESCAPE '!' OR LOWER(e.matriculeEnseignant) LIKE :motif ESCAPE '!') "
            + "ORDER BY e.nom, e.prenom, e.matriculeEnseignant")
    List<Enseignant> enseignants(UUID etablissementId, String motif, Limit limite);
}
