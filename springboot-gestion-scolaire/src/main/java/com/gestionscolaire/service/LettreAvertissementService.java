package com.gestionscolaire.service;

import com.gestionscolaire.model.LettreAvertissement;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LettreAvertissementService {

    /**
     * Génère le texte pré-rempli (modèle de l'établissement fusionné avec les données réelles de
     * l'élève sur la période) pour relecture/édition avant génération du PDF - cf. ABS-08.
     */
    String genererApercu(UUID eleveId, LocalDate debut, LocalDate fin);

    /**
     * Édite, génère le PDF et archive une lettre d'avertissement pour absences répétées,
     * destinée aux parents/tuteurs - cf. ABS-08.
     */
    LettreAvertissement generer(UUID eleveId, LocalDate debut, LocalDate fin, String contenu, UUID saisiParId);

    List<LettreAvertissement> findByEleve(UUID eleveId);

    LettreAvertissement findById(UUID id);
}
