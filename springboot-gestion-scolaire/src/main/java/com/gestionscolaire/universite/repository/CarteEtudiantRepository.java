package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.CarteEtudiant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CarteEtudiantRepository extends JpaRepository<CarteEtudiant, UUID> {

    List<CarteEtudiant> findByInscriptionIdInOrderByVersion(Collection<UUID> inscriptionIds);

    Optional<CarteEtudiant> findByCode(String code);
}
