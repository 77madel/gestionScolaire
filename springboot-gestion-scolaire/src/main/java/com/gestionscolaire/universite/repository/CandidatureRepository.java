package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.StatutCandidature;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CandidatureRepository extends JpaRepository<Candidature, UUID> {

    List<Candidature> findByCampagneIdOrderByNumero(UUID campagneId);

    List<Candidature> findByCampagneIdIn(Collection<UUID> campagneIds);

    /** De la plus ancienne à la plus récente. */
    List<Candidature> findByEleveIdInOrderByNumeroAsc(Collection<UUID> eleveIds);

    List<Candidature> findByImportId(UUID importId);

    Optional<Candidature> findByEtablissementIdAndNumeroAndEnLigneTrue(UUID etablissementId, String numero);

    /** Dernière candidature d'un étudiant. */
    Optional<Candidature> findFirstByEleveIdOrderByNumeroDesc(UUID eleveId);

    long countByCampagneIdAndEnLigneTrueAndCreeeLeAfter(UUID campagneId, LocalDateTime depuis);

    boolean existsByCampagneId(UUID campagneId);

    long countByCampagneIdAndStatut(UUID campagneId, StatutCandidature statut);

    @Query("SELECT COUNT(x) FROM Candidature x JOIN Campagne c ON c.id = x.campagneId WHERE c.formationId IN :formations AND x.statut = :statut")
    long compter(Collection<UUID> formations, StatutCandidature statut);

    long countByEtablissementIdAndStatut(UUID etablissementId, StatutCandidature statut);

    @Query("SELECT MAX(c.numero) FROM Candidature c WHERE c.etablissementId = :etablissementId AND c.numero LIKE CONCAT(:prefixe, '%')")
    Optional<String> dernierNumero(UUID etablissementId, String prefixe);

    /** Dossiers de l'année au même nom, au même téléphone ou au même numéro de diplôme (valeurs vides ignorées). */
    @Query("""
            SELECT c FROM Candidature c JOIN Campagne p ON p.id = c.campagneId
            WHERE c.etablissementId = :etablissementId AND p.anneeId = :anneeId
              AND ((UPPER(c.nom) = UPPER(:nom) AND UPPER(c.prenom) = UPPER(:prenom))
                OR (:telephone <> '' AND c.telephone = :telephone)
                OR (:diplomeNumero <> '' AND UPPER(c.diplomeNumero) = UPPER(:diplomeNumero)))
            ORDER BY c.numero
            """)
    List<Candidature> ressemblants(UUID etablissementId, UUID anneeId, String nom, String prenom, String telephone,
                                   String diplomeNumero);
}
