package com.gestionscolaire.repository;

import com.gestionscolaire.model.ModeleExamen;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ModeleExamenRepository extends JpaRepository<ModeleExamen, UUID> {

    Optional<ModeleExamen> findByEtablissementIdAndType(UUID etablissementId, TypeSessionExamen type);
}
