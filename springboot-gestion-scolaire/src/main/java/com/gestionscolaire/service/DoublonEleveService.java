package com.gestionscolaire.service;

import com.gestionscolaire.dto.DoublonDtos.RechercheDto;
import com.gestionscolaire.dto.DoublonDtos.RessemblanceDto;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.regles.Orthographe;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Repère un élève déjà enregistré, même avec une autre orthographe. Les homonymes étant très fréquents, un nom proche ne suffit
 * jamais seul : il faut aussi la naissance, un parent ou un téléphone.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DoublonEleveService {

    private static final int CHIFFRES_COMPARES = 8;
    private static final int RESSEMBLANCES_MAX = 10;

    private final EleveRepository eleveRepository;
    private final EleveTuteurRepository lienRepository;

    /** Élèves de l'école, lus une fois pour comparer plusieurs dossiers. */
    public final class Registre {

        private final List<Eleve> eleves = eleveRepository.findByEtablissementId(TenantContext.get());
        private final Map<UUID, Set<String>> telephones = new HashMap<>();

        private Registre() {
            lienRepository.telephones(TenantContext.get()).forEach(l -> telephones.computeIfAbsent((UUID) l[0], x -> new HashSet<>()).add(finDuNumero((String) l[1])));
        }

        public List<RessemblanceDto> chercher(Eleve e) {
            return chercher(new RechercheDto(e.getId(), e.getNom(), e.getPrenom(), e.getDateNaissance(), e.isNaissanceApproximative(), e.getNomPere(), e.getNomMere(),
                    List.copyOf(telephones.getOrDefault(e.getId(), Set.of()))));
        }

        private List<RessemblanceDto> chercher(RechercheDto d) {
            Set<String> numeros = d.telephones() == null ? Set.of() : d.telephones().stream().map(DoublonEleveService::finDuNumero).collect(Collectors.toSet());
            return eleves.stream().filter(e -> !e.getId().equals(d.eleveId())).map(e -> comparer(d, numeros, e)).filter(Objects::nonNull).limit(RESSEMBLANCES_MAX).toList();
        }

        private RessemblanceDto comparer(RechercheDto d, Collection<String> numeros, Eleve e) {
            boolean memeNom = Orthographe.proches(d.nom(), e.getNom()) && Orthographe.proches(d.prenom(), e.getPrenom())
                    || Orthographe.proches(d.nom(), e.getPrenom()) && Orthographe.proches(d.prenom(), e.getNom());
            boolean memeNaissance = memeNaissance(d.dateNaissance(), Boolean.TRUE.equals(d.naissanceApproximative()), e.getDateNaissance(), e.isNaissanceApproximative());
            boolean memeTelephone = telephones.getOrDefault(e.getId(), Set.of()).stream().anyMatch(t -> !t.isEmpty() && numeros.contains(t));
            boolean memePere = Orthographe.proches(d.nomPere(), e.getNomPere());
            boolean memeMere = Orthographe.proches(d.nomMere(), e.getNomMere());
            boolean memePrenom = Orthographe.proches(d.prenom(), e.getPrenom());
            // Des frères et sœurs ont les mêmes parents et le même téléphone : sans le prénom, rien à signaler.
            boolean retenu = memeNom && (memeNaissance || memeTelephone || memePere && memeMere) || memePrenom && memeNaissance && (memeTelephone || memePere && memeMere);
            if (!retenu) {
                return null;
            }
            List<String> raisons = new ArrayList<>();
            raisons.add(memeNom ? Orthographe.pareils(d.nom() + d.prenom(), e.getNom() + e.getPrenom()) ? "même nom" : "nom proche" : "même prénom");
            if (memeNaissance) {
                raisons.add("même naissance");
            }
            if (memePere) {
                raisons.add("même père");
            }
            if (memeMere) {
                raisons.add("même mère");
            }
            if (memeTelephone) {
                raisons.add("même téléphone");
            }
            return new RessemblanceDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getDateNaissance(), e.isNaissanceApproximative(), e.getNomPere(), e.getNomMere(),
                    e.getPhoto() != null && !e.getPhoto().isBlank(), raisons);
        }
    }

    public Registre registre() {
        return new Registre();
    }

    public List<RessemblanceDto> chercher(RechercheDto recherche) {
        return registre().chercher(recherche);
    }

    public List<List<RessemblanceDto>> chercher(List<RechercheDto> recherches) {
        Registre registre = registre();
        return recherches.stream().map(registre::chercher).toList();
    }

    /** « Né vers 2012 » vaut toute l'année 2012 ; un jour et un mois inversés restent la même naissance. */
    private static boolean memeNaissance(LocalDate a, boolean versA, LocalDate b, boolean versB) {
        if (a == null || b == null) {
            return false;
        }
        return a.equals(b) || (versA || versB) && a.getYear() == b.getYear()
                || a.getYear() == b.getYear() && a.getDayOfMonth() == b.getMonthValue() && a.getMonthValue() == b.getDayOfMonth();
    }

    private static String finDuNumero(String telephone) {
        String chiffres = telephone == null ? "" : telephone.replaceAll("\\D", "");
        return chiffres.length() < CHIFFRES_COMPARES ? "" : chiffres.substring(chiffres.length() - CHIFFRES_COMPARES);
    }
}
