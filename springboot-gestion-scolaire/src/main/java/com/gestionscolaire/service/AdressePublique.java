package com.gestionscolaire.service;

import com.gestionscolaire.controller.VitrinePubliqueController;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Pages publiques sans compte : l'adresse désigne l'établissement, par son nom ou son identifiant. */
@Component
@RequiredArgsConstructor
public class AdressePublique {

    private final EtablissementRepository etablissementRepository;

    /** Travaille au nom de l'établissement de l'adresse, même si le navigateur porte la session d'un autre. */
    public <T> T dans(String identifiant, Predicate<Etablissement> accepte, Supplier<T> action) {
        UUID precedent = TenantContext.get();
        TenantContext.set(etablissement(identifiant, accepte));
        try {
            return action.get();
        } finally {
            if (precedent == null) {
                TenantContext.clear();
            } else {
                TenantContext.set(precedent);
            }
        }
    }

    /** Fin de l'adresse publique : le nom si aucun autre établissement ne le porte, sinon l'identifiant. */
    public String identifiant(Predicate<Etablissement> accepte) {
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        String nom = VitrinePubliqueController.slugifier(etablissement.getNom());
        return !nom.isEmpty() && parNom(nom, accepte).size() == 1 ? nom : etablissement.getId().toString();
    }

    public String nom() {
        return etablissementRepository.findById(TenantContext.get()).map(Etablissement::getNom).orElseThrow();
    }

    private UUID etablissement(String identifiant, Predicate<Etablissement> accepte) {
        Optional<Etablissement> trouve;
        try {
            trouve = etablissementRepository.findById(UUID.fromString(identifiant));
        } catch (IllegalArgumentException pasUnUuid) {
            List<Etablissement> homonymes = parNom(VitrinePubliqueController.slugifier(identifiant), accepte);
            trouve = homonymes.size() == 1 ? Optional.of(homonymes.get(0)) : Optional.empty();
        }
        return trouve.filter(e -> e.isStatutActif() && accepte.test(e)).map(Etablissement::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Cette page n'existe pas."));
    }

    private List<Etablissement> parNom(String nom, Predicate<Etablissement> accepte) {
        return etablissementRepository.findAll().stream().filter(e -> e.isStatutActif() && accepte.test(e) && VitrinePubliqueController.slugifier(e.getNom()).equals(nom)).toList();
    }
}
