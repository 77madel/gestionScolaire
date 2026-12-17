package com.gestionscolaire.service;

import com.gestionscolaire.dto.StatistiqueDepenseDto;
import com.gestionscolaire.model.Depense;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface DepenseService {
    Depense create(Depense depense);
    Depense update(UUID id, Depense depense);
    Depense findById(UUID id);
    List<Depense> findByAnneeScolaire(UUID anneeScolaireId);
    void deleteById(UUID id);

    /** Remplace le justificatif existant s'il y en avait déjà un (ex. erreur à la première saisie). */
    Depense uploaderJustificatif(UUID id, MultipartFile fichier);

    /** Total des dépenses de l'année, ventilé par catégorie - cf. signalement "suivre toutes les dépenses". */
    StatistiqueDepenseDto statistiques(UUID anneeScolaireId);
}
