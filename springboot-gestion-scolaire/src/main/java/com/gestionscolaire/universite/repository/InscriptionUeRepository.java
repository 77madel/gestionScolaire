package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.InscriptionUe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface InscriptionUeRepository extends JpaRepository<InscriptionUe, UUID> {

    List<InscriptionUe> findByInscriptionId(UUID inscriptionId);

    List<InscriptionUe> findByInscriptionIdIn(Collection<UUID> inscriptionIds);
}
