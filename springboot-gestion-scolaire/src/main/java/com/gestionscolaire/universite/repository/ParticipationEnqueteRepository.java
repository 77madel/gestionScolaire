package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ParticipationEnquete;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface ParticipationEnqueteRepository extends JpaRepository<ParticipationEnquete, UUID> {

    List<ParticipationEnquete> findByEnqueteId(UUID enqueteId);

    List<ParticipationEnquete> findByEnqueteIdAndInscriptionId(UUID enqueteId, UUID inscriptionId);

    @Modifying
    @Query("DELETE FROM ParticipationEnquete p WHERE p.enqueteId = :enqueteId")
    void effacer(UUID enqueteId);
}
