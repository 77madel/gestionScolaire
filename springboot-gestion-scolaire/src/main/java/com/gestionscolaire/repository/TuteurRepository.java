package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface TuteurRepository extends JpaRepository<Tuteur, UUID> {

    @Query("SELECT l.tuteur FROM EleveTuteur l WHERE l.eleve.id = :eleveId ORDER BY l.tuteurPrincipal DESC, l.id")
    List<Tuteur> findByEleveId(@Param("eleveId") UUID eleveId);

    /** Responsables qui reçoivent les absences et les retards. */
    @Query("SELECT l.tuteur FROM EleveTuteur l WHERE l.eleve.id = :eleveId AND l.recoitAlertes = TRUE ORDER BY l.tuteurPrincipal DESC, l.id")
    List<Tuteur> findPourAlertes(@Param("eleveId") UUID eleveId);

    @Query("SELECT l.tuteur FROM EleveTuteur l WHERE l.eleve.id = :eleveId AND l.recoitBulletin = TRUE ORDER BY l.tuteurPrincipal DESC, l.id")
    List<Tuteur> findPourBulletins(@Param("eleveId") UUID eleveId);

    @Query("SELECT COUNT(l) > 0 FROM EleveTuteur l WHERE l.eleve.id = :eleveId AND l.tuteur.utilisateur.id = :utilisateurId")
    boolean existsByEleveIdAndUtilisateurId(@Param("eleveId") UUID eleveId, @Param("utilisateurId") UUID utilisateurId);

    @Query("SELECT COUNT(l) > 0 FROM EleveTuteur l WHERE l.eleve.id = :eleveId AND l.tuteur.utilisateur.id = :utilisateurId AND l.recoitBulletin = TRUE")
    boolean recoitLesBulletins(@Param("eleveId") UUID eleveId, @Param("utilisateurId") UUID utilisateurId);

    /** Personnes joignables à ce numéro, quelle que soit sa ponctuation. */
    @Query(value = "SELECT * FROM tuteur WHERE etablissement_id = :etablissementId AND right(regexp_replace(telephone, '\\D', '', 'g'), 8) = :numero", nativeQuery = true)
    List<Tuteur> findParTelephone(@Param("etablissementId") UUID etablissementId, @Param("numero") String numero);

    List<Tuteur> findByEtablissementIdAndEmailIgnoreCase(UUID etablissementId, String email);

    @Query("SELECT t FROM Tuteur t WHERE t.etablissementId = :etablissementId AND (LOWER(CONCAT(t.prenom, ' ', t.nom, ' ', t.prenom)) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR t.telephone LIKE CONCAT('%', :q, '%')) ORDER BY t.nom, t.prenom")
    List<Tuteur> chercher(@Param("etablissementId") UUID etablissementId, @Param("q") String q, Pageable pageable);

    /** Responsables des élèves admis dans ces classes : ceux qui reçoivent les alertes, ou le responsable principal. */
    @Query("SELECT DISTINCT t FROM EleveTuteur l JOIN l.tuteur t LEFT JOIN FETCH t.utilisateur WHERE (l.recoitAlertes = TRUE OR l.tuteurPrincipal = TRUE) AND l.eleve.id IN "
            + "(SELECT i.eleve.id FROM Inscription i WHERE i.classe.id IN :classes AND i.statut IN (com.gestionscolaire.model.enums.StatutDossier.VALIDE, com.gestionscolaire.model.enums.StatutDossier.PROVISOIRE)) "
            + "ORDER BY t.nom, t.prenom, t.id")
    List<Tuteur> desClasses(@Param("classes") java.util.Collection<UUID> classes);

    @Query(value = "SELECT * FROM tuteur WHERE etablissement_id = :etablissementId AND right(regexp_replace(COALESCE(NULLIF(numero_whatsapp, ''), telephone), '\\D', '', 'g'), 8) = :numero", nativeQuery = true)
    List<Tuteur> findParWhatsapp(@Param("etablissementId") UUID etablissementId, @Param("numero") String numero);

    @Query("SELECT t FROM Tuteur t WHERE t.etablissementId = :etablissementId AND t.injoignableLe IS NOT NULL ORDER BY t.injoignableLe DESC")
    List<Tuteur> injoignables(@Param("etablissementId") UUID etablissementId);

    /** (accord donné, demande sans réponse, arrêt demandé) */
    @Query("SELECT COUNT(CASE WHEN t.whatsappAccordLe IS NOT NULL AND t.whatsappArretLe IS NULL THEN 1 END), "
            + "COUNT(CASE WHEN t.whatsappDemandeLe IS NOT NULL AND t.whatsappAccordLe IS NULL AND t.whatsappArretLe IS NULL THEN 1 END), COUNT(t.whatsappArretLe) "
            + "FROM Tuteur t WHERE t.etablissementId = :etablissementId")
    List<Object[]> accordsWhatsapp(@Param("etablissementId") UUID etablissementId);
}
