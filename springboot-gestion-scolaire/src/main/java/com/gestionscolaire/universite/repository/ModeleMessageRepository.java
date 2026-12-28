package com.gestionscolaire.universite.repository;

import com.gestionscolaire.universite.model.ModeleMessage;
import com.gestionscolaire.universite.model.TypeMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ModeleMessageRepository extends JpaRepository<ModeleMessage, UUID> {

    List<ModeleMessage> findByEtablissementId(UUID etablissementId);

    Optional<ModeleMessage> findByEtablissementIdAndType(UUID etablissementId, TypeMessage type);
}
