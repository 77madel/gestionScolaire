package com.gestionscolaire.universite.repository;

import com.gestionscolaire.model.Eleve;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Recherche et échéance des dossiers d'étudiants. */
public interface DossierRepository extends Repository<Eleve, UUID> {

    /**
     * Étudiants dont le nom, le matricule (celui d'un dossier réuni compris) ou le téléphone contient le texte cherché.
     * etat : TOUS (sauf archivés), PRESENT, SUSPENDU, SORTI ou ARCHIVE. partout : sans limite de formation. telephone : vide si le texte n'est pas un numéro.
     */
    @Query("""
            SELECT e FROM Eleve e WHERE e.etablissementId = :etablissementId
              AND (:partout = true OR e.id IN (SELECT i.eleveId FROM InscriptionUniversitaire i WHERE i.formationId IN :formations))
              AND (:texte = '' OR LOWER(CONCAT(e.nom, ' ', e.prenom)) LIKE CONCAT('%', :texte, '%') OR LOWER(CONCAT(e.prenom, ' ', e.nom)) LIKE CONCAT('%', :texte, '%')
                OR LOWER(e.matricule) LIKE CONCAT('%', :texte, '%')
                OR e.id IN (SELECT f.gardeId FROM Fusion f WHERE f.statut = com.gestionscolaire.universite.model.StatutFusion.FAITE AND LOWER(f.doubleMatricule) = :texte)
                OR (:telephone <> '' AND (e.id IN (SELECT c.eleveId FROM Coordonnees c WHERE c.telephone LIKE CONCAT('%', :telephone, '%'))
                  OR e.id IN (SELECT d.eleveId FROM Candidature d WHERE d.telephone LIKE CONCAT('%', :telephone, '%')))))
              AND ((:etat = 'ARCHIVE' AND e.id IN (SELECT a.eleveId FROM ArchiveDossier a)) OR (:etat <> 'ARCHIVE' AND e.id NOT IN (SELECT a.eleveId FROM ArchiveDossier a)))
              AND (:etat IN ('TOUS', 'ARCHIVE')
                OR (:etat = 'SORTI' AND e.statutScolarite = com.gestionscolaire.model.enums.StatutScolarite.SORTI)
                OR (:etat <> 'SORTI' AND e.statutScolarite <> com.gestionscolaire.model.enums.StatutScolarite.SORTI
                  AND ((:etat = 'SUSPENDU' AND e.id IN (SELECT s.eleveId FROM Depart s WHERE s.dateRetour IS NULL))
                    OR (:etat = 'PRESENT' AND e.id NOT IN (SELECT s.eleveId FROM Depart s WHERE s.dateRetour IS NULL)))))
            """)
    Page<Eleve> chercher(UUID etablissementId, boolean partout, Collection<UUID> formations, String texte, String telephone, String etat, Pageable pageable);

    interface Echu {
        UUID getId();

        LocalDate getActivite();
    }

    /** Dossiers dont la dernière activité (fin de la dernière année d'inscription, ou sortie en cours) est au plus tard ce jour-là. */
    @Query(value = """
            SELECT x.id AS id, x.activite AS activite FROM (
              SELECT e.id, GREATEST((SELECT MAX(a.date_fin) FROM univ_inscription i JOIN annee_scolaire a ON a.id = i.annee_id WHERE i.eleve_id = e.id AND i.statut <> 'ANNULEE'),
                (SELECT MAX(COALESCE(d.date_retour, d.date_effet)) FROM univ_depart d WHERE d.eleve_id = e.id), e.date_inscription_initiale) AS activite
              FROM eleve e WHERE e.etablissement_id = :etablissementId AND e.supprime = false AND NOT EXISTS (SELECT 1 FROM univ_archive_dossier z WHERE z.eleve_id = e.id)) x
            WHERE x.activite <= :limite ORDER BY x.activite
            """, nativeQuery = true)
    List<Echu> echus(UUID etablissementId, LocalDate limite);
}
