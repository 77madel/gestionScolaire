package com.gestionscolaire.repository;

import com.gestionscolaire.model.MessageVocal;
import com.gestionscolaire.model.enums.TypeMessageFamille;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.*;

public interface MessageVocalRepository extends JpaRepository<MessageVocal, UUID> {

    Optional<MessageVocal> findByEtablissementIdAndTypeAndLangue(UUID etablissementId, TypeMessageFamille type, String langue);

    /** (type, langue), sans charger le son */
    @Query("SELECT v.type, v.langue FROM MessageVocal v WHERE v.etablissementId = :etablissementId ORDER BY v.langue")
    List<Object[]> disponibles(UUID etablissementId);
}
