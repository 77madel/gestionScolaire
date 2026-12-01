package com.gestionscolaire.service;

import com.gestionscolaire.model.DevoirSoumission;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface DevoirSoumissionService {

    DevoirSoumission findById(UUID id);

    /** Vue enseignant : toutes les soumissions d'un devoir (vérifie qu'il en est bien l'auteur). */
    List<DevoirSoumission> findByDevoir(UUID devoirId);

    /**
     * Soumission (ou re-soumission) par l'élève connecté - espace élève "Devoirs". Une re-soumission
     * remplace le fichier précédent et réinitialise une éventuelle correction déjà faite.
     */
    DevoirSoumission soumettre(UUID devoirId, UUID utilisateurId, MultipartFile fichier);

    /** Correction par l'enseignant auteur du devoir : note, appréciation, fichier corrigé optionnel. */
    DevoirSoumission corriger(UUID soumissionId, BigDecimal note, String appreciation, MultipartFile fichierCorrige);
}
