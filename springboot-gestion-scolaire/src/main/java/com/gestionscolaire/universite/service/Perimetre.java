package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.LimiteCompteRepository;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Ce que le compte connecté voit de l'université. Sans limite, chaque méthode rend la liste reçue. */
final class Perimetre {

    /** null : toute l'université. */
    private final Set<UUID> formations;
    private final LimiteCompteRepository limites;
    private final InscriptionUniversitaireRepository inscriptions;

    Perimetre(Set<UUID> formations, LimiteCompteRepository limites, InscriptionUniversitaireRepository inscriptions) {
        this.formations = formations;
        this.limites = limites;
        this.inscriptions = inscriptions;
    }

    boolean limite() {
        return formations != null;
    }

    Set<UUID> formations() {
        return formations;
    }

    boolean contient(UUID formationId) {
        return formations == null || formations.contains(formationId);
    }

    <T> List<T> parFormation(Collection<T> liste, Function<T, UUID> formation) {
        return liste.stream().filter(x -> contient(formation.apply(x))).toList();
    }

    List<InscriptionUniversitaire> inscriptions(Collection<InscriptionUniversitaire> liste) {
        return parFormation(liste, InscriptionUniversitaire::getFormationId);
    }

    <T> List<T> parInscription(Collection<T> liste, Function<T, UUID> inscription) {
        if (!limite()) {
            return List.copyOf(liste);
        }
        Set<UUID> ids = inscriptions(inscriptions.findAllById(liste.stream().map(inscription).collect(Collectors.toSet()))).stream()
                .map(InscriptionUniversitaire::getId).collect(Collectors.toSet());
        return liste.stream().filter(x -> ids.contains(inscription.apply(x))).toList();
    }

    /** Un étudiant inscrit dans deux facultés est vu par chacune. */
    <T> List<T> parEtudiant(Collection<T> liste, Function<T, UUID> eleve) {
        Set<UUID> eleves = !limite() ? Set.of() : formations.isEmpty() ? new HashSet<>() : limites.eleves(formations);
        return liste.stream().filter(x -> !limite() || eleves.contains(eleve.apply(x))).toList();
    }

    /** Un cours commun à deux formations est vu par chacune. */
    List<Seance> seances(Collection<Seance> liste) {
        Set<UUID> ids = !limite() ? Set.of() : formations.isEmpty() ? new HashSet<>() : limites.seances(formations);
        return liste.stream().filter(s -> !limite() || ids.contains(s.getId())).toList();
    }
}
