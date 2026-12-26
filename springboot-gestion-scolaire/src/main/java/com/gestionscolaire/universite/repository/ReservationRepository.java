package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.Reservation;
import com.gestionscolaire.universite.model.StatutReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    List<Reservation> findByOuvrageIdInAndStatutInOrderByDemandeeLe(Collection<UUID> ouvrageIds, Collection<StatutReservation> statuts);

    List<Reservation> findByEtablissementIdAndStatutInOrderByDemandeeLe(UUID etablissementId, Collection<StatutReservation> statuts);

    Optional<Reservation> findByExemplaireIdAndStatut(UUID exemplaireId, StatutReservation statut);

    @Query("SELECT r FROM Reservation r WHERE (r.eleveId = :lecteurId OR r.enseignantId = :lecteurId) AND r.statut IN :statuts ORDER BY r.demandeeLe")
    List<Reservation> duLecteur(UUID lecteurId, Collection<StatutReservation> statuts);
}
