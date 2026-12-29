package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.StatutJury;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JuryRepository extends JpaRepository<Jury, UUID> {

    Optional<Jury> findByAnneeIdAndFormationIdAndSemestreAndSession(UUID anneeId, UUID formationId, int semestre, int session);

    List<Jury> findByAnneeIdAndFormationIdAndSemestreOrderBySessionAsc(UUID anneeId, UUID formationId, int semestre);

    List<Jury> findByAnneeIdAndStatut(UUID anneeId, StatutJury statut);

    List<Jury> findByFormationId(UUID formationId);

    /** Jurys où siège cette personne, comme président ou comme membre. */
    @Query("SELECT j FROM Jury j WHERE j.presidentId = :utilisateurId OR j.id IN (SELECT m.juryId FROM JuryMembre m WHERE m.utilisateurId = :utilisateurId)")
    List<Jury> siegeant(UUID utilisateurId);

    /** Comptes membres ou présidents d'un jury d'une année qui n'est pas clôturée. */
    @Query(value = "SELECT m.utilisateur_id FROM univ_jury_membre m JOIN univ_jury j ON j.id = m.jury_id JOIN univ_annee a ON a.annee_id = j.annee_id "
            + "WHERE j.etablissement_id = :etablissementId AND a.etat <> 'CLOTUREE' "
            + "UNION SELECT j.president_id FROM univ_jury j JOIN univ_annee a ON a.annee_id = j.annee_id "
            + "WHERE j.etablissement_id = :etablissementId AND a.etat <> 'CLOTUREE' AND j.president_id IS NOT NULL", nativeQuery = true)
    List<UUID> membresDeJury(UUID etablissementId);
}
