package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.Coordonnees;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.CoordonneesRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Où écrire à quelqu'un : ce qu'il a tenu à jour, sinon son dossier de candidature, sinon son compte. */
@Component
@RequiredArgsConstructor
class Contacts {

    private final CoordonneesRepository coordonneesRepository;
    private final CandidatureRepository candidatureRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final UtilisateurRepository utilisateurRepository;

    /** email et telephone : null s'ils ne sont pas connus. formationId : null pour un enseignant. */
    record Personne(String prenom, String nom, String matricule, UUID eleveId, UUID candidatureId, UUID enseignantId, UUID formationId, String email, String telephone, Utilisateur compte) {

        String nomComplet() {
            return prenom + " " + nom;
        }
    }

    List<Personne> etudiants(Collection<Eleve> eleves) {
        List<UUID> ids = eleves.stream().map(Eleve::getId).distinct().toList();
        Map<UUID, Coordonnees> coordonnees = coordonneesRepository.findAllById(ids).stream().collect(Collectors.toMap(Coordonnees::getEleveId, Function.identity()));
        Map<UUID, Candidature> candidatures = candidatureRepository.findByEleveIdInOrderByNumeroAsc(ids).stream()
                .collect(Collectors.toMap(Candidature::getEleveId, Function.identity(), (ancienne, recente) -> recente));
        Map<UUID, UUID> formations = inscriptionRepository.findByEleveIdIn(ids).stream().filter(i -> i.getStatut() != StatutInscription.ANNULEE)
                .sorted(Comparator.comparing(InscriptionUniversitaire::getDateInscription))
                .collect(Collectors.toMap(InscriptionUniversitaire::getEleveId, InscriptionUniversitaire::getFormationId, (ancienne, recente) -> recente));
        // Lus ensemble : sinon, un compte à la fois.
        utilisateurRepository.findAllById(eleves.stream().map(Eleve::getUtilisateur).filter(Objects::nonNull).map(Utilisateur::getId).toList());
        return eleves.stream().collect(Collectors.toMap(Eleve::getId, Function.identity(), (a, b) -> a, java.util.LinkedHashMap::new)).values().stream().map(e -> {
            Coordonnees c = coordonnees.get(e.getId());
            Candidature d = candidatures.get(e.getId());
            Utilisateur u = e.getUtilisateur();
            return new Personne(e.getPrenom(), e.getNom(), e.getMatricule(), e.getId(), null, null, formations.get(e.getId()),
                    premier(c == null ? null : c.getEmail(), d == null ? null : d.getEmail(), u == null ? null : u.getEmail()),
                    premier(c == null ? null : c.getTelephone(), d == null ? null : d.getTelephone(), u == null ? null : u.getTelephone()), u);
        }).toList();
    }

    Personne enseignant(Enseignant e) {
        Utilisateur u = e.getUtilisateur();
        return new Personne(e.getPrenom(), e.getNom(), e.getMatriculeEnseignant(), null, null, e.getId(), null, premier(e.getEmail(), u == null ? null : u.getEmail()),
                premier(e.getTelephone(), u == null ? null : u.getTelephone()), u);
    }

    /** eleveId et formationId : ceux de l'étudiant suivi. */
    Personne garant(Utilisateur compte, UUID eleveId, UUID formationId) {
        return new Personne(compte.getPrenom(), compte.getNom(), null, eleveId, null, null, formationId, premier(compte.getEmail()), premier(compte.getTelephone()), compte);
    }

    Personne candidat(Candidature c, UUID formationId) {
        return new Personne(c.getPrenom(), c.getNom(), null, null, c.getId(), null, formationId, premier(c.getEmail()), premier(c.getTelephone()), null);
    }

    private static String premier(String... valeurs) {
        return Stream.of(valeurs).filter(v -> v != null && !v.isBlank()).map(String::trim).findFirst().orElse(null);
    }
}
