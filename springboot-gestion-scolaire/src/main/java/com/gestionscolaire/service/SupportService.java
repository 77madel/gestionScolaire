package com.gestionscolaire.service;

import com.gestionscolaire.model.Support;
import com.gestionscolaire.model.enums.TypeSupport;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface SupportService {

    /**
     * Ajoute un support à un chapitre. Pour TypeSupport.LIEN, url doit être renseignée (fichier
     * ignoré) ; pour les autres types, fichier doit être renseigné (url ignorée) et son format
     * validé selon le type.
     */
    Support ajouter(UUID chapitreId, String titre, TypeSupport type, Integer ordre, MultipartFile fichier, String url);

    List<Support> findByChapitre(UUID chapitreId);

    Support findById(UUID id);

    Support renommer(UUID id, String titre, Integer ordre);

    void deleteById(UUID id);
}
