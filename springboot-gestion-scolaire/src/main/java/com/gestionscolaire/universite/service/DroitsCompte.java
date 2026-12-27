package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.model.DroitTemporaire;
import com.gestionscolaire.universite.model.RoleUniversite;
import com.gestionscolaire.universite.repository.DroitTemporaireRepository;
import com.gestionscolaire.universite.repository.RoleCompteRepository;
import com.gestionscolaire.universite.repository.RoleUniversiteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Droits d'un compte au moment de la requête : relus à chaque fois, un changement s'applique tout de suite (EF-SEC-05). */
@Component
@RequiredArgsConstructor
class DroitsCompte {

    /** methodes : par exemple « POST|PUT ». */
    private record Adresse(Set<String> methodes, PathPattern chemin, Droit droit) {
    }

    private static final List<Adresse> ADRESSES = lireAdresses();

    private final UtilisateurRepository utilisateurRepository;
    private final RoleUniversiteRepository roleRepository;
    private final RoleCompteRepository roleCompteRepository;
    private final DroitTemporaireRepository temporaireRepository;
    private final PerimetreCompte perimetreCompte;

    /** Vide si l'adresse ne dépend d'aucun droit réglable. */
    static Optional<Droit> pour(String methode, String chemin) {
        PathContainer adresse = PathContainer.parsePath(chemin);
        // Spring répond à HEAD avec la méthode GET du contrôleur.
        String lue = "HEAD".equals(methode) ? "GET" : methode;
        return ADRESSES.stream().filter(a -> a.methodes().contains(lue) && a.chemin().matches(adresse)).map(Adresse::droit).findFirst();
    }

    /**
     * Décision pour une adresse ; vide si les règles habituelles de SecurityConfig décident : adresse sans droit
     * réglable, ou compte dont la direction n'a rien changé.
     */
    Optional<Boolean> decider(String login, String methode, String chemin) {
        return pour(methode, chemin).flatMap(droit -> utilisateurRepository.findByLogin(login).flatMap(this::regles).map(droits -> droits.contains(droit)));
    }

    boolean possede(Utilisateur utilisateur, Droit droit) {
        return utilisateur != null && de(utilisateur).contains(droit);
    }

    /** La direction a tous les droits : elle ne peut pas se retirer le moyen de les redonner. */
    Set<Droit> de(Utilisateur utilisateur) {
        return utilisateur.getRole() == Role.ADMINISTRATEUR ? EnumSet.allOf(Droit.class) : regles(utilisateur).orElseGet(() -> Droit.parDefaut(utilisateur.getRole()));
    }

    /** Vide quand le compte a exactement les droits par défaut de son rôle. */
    private Optional<Set<Droit>> regles(Utilisateur utilisateur) {
        if (!Droit.BASES.contains(utilisateur.getRole())) {
            return Optional.empty();
        }
        Optional<RoleUniversite> role = role(utilisateur);
        List<Droit> temporaires = temporaireRepository.findByUtilisateurIdAndJusquAuGreaterThanEqual(utilisateur.getId(), LocalDate.now()).stream()
                .map(DroitTemporaire::getDroit).toList();
        boolean limite = perimetreCompte.limite(utilisateur);
        if (role.isEmpty() && temporaires.isEmpty() && !limite) {
            return Optional.empty();
        }
        Set<Droit> droits = EnumSet.noneOf(Droit.class);
        droits.addAll(role.map(RoleUniversite::droits).orElseGet(() -> Droit.parDefaut(utilisateur.getRole())));
        droits.addAll(Droit.completer(temporaires));
        if (limite) {
            droits.removeAll(Droit.TOUTE_UNIVERSITE);
        }
        return Optional.of(droits);
    }

    /** Un rôle composé pour une autre base ne compte plus quand le rôle du compte a changé depuis. */
    private Optional<RoleUniversite> role(Utilisateur utilisateur) {
        UUID etablissement = utilisateur.getEtablissementId() == null ? TenantContext.get() : utilisateur.getEtablissementId();
        return roleCompteRepository.findById(utilisateur.getId()).flatMap(r -> roleRepository.findById(r.getRoleId())).filter(r -> r.getBase() == utilisateur.getRole())
                .or(() -> roleRepository.findByEtablissementIdAndBaseAndNomIsNull(etablissement, utilisateur.getRole()));
    }

    private static List<Adresse> lireAdresses() {
        List<Adresse> adresses = new ArrayList<>();
        for (Droit droit : Droit.values()) {
            for (String adresse : droit.getAdresses()) {
                String[] parties = adresse.split(" ", 2);
                adresses.add(new Adresse(Set.of(parties[0].split("\\|")), PathPatternParser.defaultInstance.parse(parties[1]), droit));
            }
        }
        return adresses;
    }
}
