package com.gestionscolaire.viescolaire;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Les élèves de l'année en cours, avec leur classe. */
@Component
@RequiredArgsConstructor
class ElevesPresents {

    private final EtablissementRepository etablissementRepository;
    private final InscriptionRepository inscriptionRepository;

    Optional<AnneeScolaire> annee() {
        return etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive);
    }

    Map<UUID, Inscription> parEleve() {
        return annee().map(a -> inscriptionRepository.findComptes(a.getId(), TenantContext.get()).stream().collect(Collectors.toMap(i -> i.getEleve().getId(), Function.identity(), (a1, b) -> a1))).orElse(Map.of());
    }

    /** Seulement si l'élève est inscrit cette année. */
    Optional<Inscription> inscription(UUID eleve) {
        return annee().flatMap(a -> inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve, a.getId()));
    }

    static String classe(Map<UUID, Inscription> eleves, UUID eleve) {
        Inscription i = eleves.get(eleve);
        return i == null ? null : i.getClasse().getNom();
    }

    static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
