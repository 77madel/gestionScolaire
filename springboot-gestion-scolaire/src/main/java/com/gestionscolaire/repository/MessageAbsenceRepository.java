package com.gestionscolaire.repository;

import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.*;
import java.util.*;

public interface MessageAbsenceRepository extends JpaRepository<MessageAbsence, UUID> {

    List<MessageAbsence> findByEleveIdAndDateAndStatutNot(UUID eleveId, LocalDate date, StatutMessageAbsence statut);

    @Query("SELECT m.id FROM MessageAbsence m WHERE m.etablissementId = :etablissementId AND m.statut = com.gestionscolaire.model.enums.StatutMessageAbsence.EN_ATTENTE AND m.prevuLe <= :maintenant ORDER BY m.prevuLe")
    List<UUID> aEnvoyer(@Param("etablissementId") UUID etablissementId, @Param("maintenant") LocalDateTime maintenant);

    @EntityGraph(attributePaths = {"eleve", "eleve.utilisateur", "tuteur", "tuteur.utilisateur"})
    List<MessageAbsence> findByEtablissementIdAndStatutOrderByDateDesc(UUID etablissementId, StatutMessageAbsence statut);
}
