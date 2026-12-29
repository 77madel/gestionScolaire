package com.gestionscolaire.repository;

import com.gestionscolaire.model.ModeleMessageEcole;
import com.gestionscolaire.model.enums.TypeMessageFamille;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface ModeleMessageEcoleRepository extends JpaRepository<ModeleMessageEcole, UUID> {

    List<ModeleMessageEcole> findByEtablissementId(UUID etablissementId);

    Optional<ModeleMessageEcole> findByEtablissementIdAndType(UUID etablissementId, TypeMessageFamille type);
}
