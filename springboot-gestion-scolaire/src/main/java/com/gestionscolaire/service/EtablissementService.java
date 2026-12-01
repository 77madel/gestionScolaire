package com.gestionscolaire.service;

import com.gestionscolaire.model.Etablissement;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface EtablissementService {
    Etablissement create(Etablissement etablissement);
    Etablissement update(UUID id, Etablissement etablissement);
    Etablissement findById(UUID id);
    Etablissement getConfiguration();

    /** Valide, stocke et rattache le logo de l'établissement (remplace l'ancien le cas échéant). */
    Etablissement uploaderLogo(UUID id, MultipartFile fichier);

    /** Valide, stocke et rattache la maquette PDF personnalisée du bulletin (remplace l'ancienne le cas échéant). */
    Etablissement uploaderMaquetteBulletin(UUID id, MultipartFile fichier);

    void deleteById(UUID id);
}
