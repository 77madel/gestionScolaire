package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.universite.model.Exemplaire;
import com.gestionscolaire.universite.model.Ouvrage;
import com.gestionscolaire.universite.model.Pret;
import com.gestionscolaire.universite.repository.ExemplaireRepository;
import com.gestionscolaire.universite.repository.OuvrageRepository;
import com.gestionscolaire.universite.repository.PretRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Livres qu'un lecteur doit encore à la bibliothèque : ils empêchent son quitus (EF-BIB-05). */
@Component
@RequiredArgsConstructor
class DettesBibliotheque {

    private final EleveRepository eleveRepository;
    private final PretRepository pretRepository;
    private final ExemplaireRepository exemplaireRepository;
    private final OuvrageRepository ouvrageRepository;

    /** Chaque université nomme ses quitus comme elle veut : « Bibliothèque », « Bibliothèque centrale »... */
    static boolean estBibliotheque(String service) {
        return ThemeProche.sansAccents(service).contains("bibliotheque");
    }

    void exigerAucune(UUID eleveId) {
        Eleve eleve = eleveRepository.findById(eleveId).orElseThrow(() -> new ResourceNotFoundException("Étudiant", eleveId));
        exigerAucune(eleveId, VueMemoire.nom(eleve) + " (" + eleve.getMatricule() + ")");
    }

    void exigerAucune(UUID lecteurId, String nom) {
        List<UUID> exemplaires = pretRepository.ouverts(lecteurId).stream().map(Pret::getExemplaireId).toList();
        if (!exemplaires.isEmpty()) {
            String titres = ouvrageRepository.findAllById(exemplaireRepository.findAllById(exemplaires).stream().map(Exemplaire::getOuvrageId).distinct().toList()).stream()
                    .map(Ouvrage::getTitre).sorted().collect(Collectors.joining(" », « ", "« ", " »"));
            throw new RegleGestionException("Pas de quitus de la bibliothèque pour " + nom + " : il manque " + titres + ".");
        }
    }
}
