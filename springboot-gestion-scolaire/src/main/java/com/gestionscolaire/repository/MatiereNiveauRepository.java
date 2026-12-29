package com.gestionscolaire.repository;

import com.gestionscolaire.model.MatiereNiveau;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MatiereNiveauRepository extends JpaRepository<MatiereNiveau, UUID> {

    List<MatiereNiveau> findByNiveauId(UUID niveauId);

    List<MatiereNiveau> findByMatiereId(UUID matiereId);

    Optional<MatiereNiveau> findByMatiereIdAndNiveauId(UUID matiereId, UUID niveauId);

    /** Lignes génériques : s'appliquent à toutes les classes du niveau, quelle que soit leur filière - cf. CLS-04. */
    List<MatiereNiveau> findByNiveauIdAndFiliereIsNull(UUID niveauId);

    /** Lignes spécifiques à une filière précise du niveau - cf. CLS-04. */
    List<MatiereNiveau> findByNiveauIdAndFiliereId(UUID niveauId, UUID filiereId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"matiere"})
    List<MatiereNiveau> findByEtablissementId(UUID etablissementId);

    List<MatiereNiveau> findByNiveauIdAndEtablissementId(UUID niveauId, UUID etablissementId);

    List<MatiereNiveau> findByMatiereIdAndEtablissementId(UUID matiereId, UUID etablissementId);

    List<MatiereNiveau> findByNiveauIdAndFiliereIsNullAndEtablissementId(UUID niveauId, UUID etablissementId);

    List<MatiereNiveau> findByNiveauIdAndFiliereIdAndEtablissementId(UUID niveauId, UUID filiereId, UUID etablissementId);

    /** Utilisé pour détecter les doublons matière+niveau+filière, y compris lors d'une mise à jour (cf. verifierUnicite). */
    @Query("SELECT mn FROM MatiereNiveau mn WHERE mn.matiere.id = :matiereId AND mn.niveau.id = :niveauId "
            + "AND ((:filiereId IS NULL AND mn.filiere IS NULL) OR (mn.filiere.id = :filiereId))")
    Optional<MatiereNiveau> findByMatiereIdAndNiveauIdAndFiliereId(@Param("matiereId") UUID matiereId, @Param("niveauId") UUID niveauId,
                              @Param("filiereId") UUID filiereId);
}
