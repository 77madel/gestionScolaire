package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.EtatCivil;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.EtatCivilRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Nationalité des étudiants : celle que tient la scolarité, sinon celle de la dernière candidature. */
@Component
@RequiredArgsConstructor
class Nationalites {

    private final EtatCivilRepository etatCivilRepository;
    private final CandidatureRepository candidatureRepository;

    /** Un étudiant sans nationalité connue est absent du résultat. */
    Map<UUID, String> de(Collection<UUID> eleveIds) {
        Map<UUID, String> nationalites = new HashMap<>();
        for (Candidature c : candidatureRepository.findByEleveIdInOrderByNumeroAsc(eleveIds)) {
            if (AdmissionService.vide(c.getNationalite()) != null) {
                nationalites.put(c.getEleveId(), propre(c.getNationalite()));
            }
        }
        etatCivilRepository.findAllById(eleveIds).forEach(e -> nationalites.put(e.getEleveId(), e.getNationalite()));
        return nationalites;
    }

    void enregistrer(UUID eleveId, String nationalite) {
        if (AdmissionService.vide(nationalite) == null) {
            etatCivilRepository.findById(eleveId).ifPresent(etatCivilRepository::delete);
        } else {
            EtatCivil e = etatCivilRepository.findById(eleveId).orElseGet(() -> EtatCivil.builder().eleveId(eleveId).build());
            e.setNationalite(propre(nationalite));
            etatCivilRepository.save(e);
        }
    }

    /** « malienne » et « MALIENNE » comptent ensemble. */
    private static String propre(String nationalite) {
        String texte = nationalite.trim().replaceAll("\\s+", " ").toLowerCase();
        return texte.substring(0, 1).toUpperCase() + texte.substring(1);
    }
}
