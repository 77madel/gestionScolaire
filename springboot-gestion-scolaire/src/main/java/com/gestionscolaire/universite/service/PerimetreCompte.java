package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.LimiteCompteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Périmètre du compte connecté, lu une fois par requête : un changement s'applique à la requête suivante (EF-SEC-05). */
@Component
@RequiredArgsConstructor
public class PerimetreCompte {

    private static final String ATTRIBUT = PerimetreCompte.class.getName();

    private final LimiteCompteRepository limiteRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;

    /** Une tâche planifiée ou une page publique n'a pas de compte : elle travaille sur toute l'université. */
    Perimetre courant() {
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        if (requete == null || connecte == null) {
            return perimetre(null);
        }
        if (requete.getAttribute(ATTRIBUT, RequestAttributes.SCOPE_REQUEST) instanceof Perimetre lu) {
            return lu;
        }
        Perimetre perimetre = perimetre(utilisateurRepository.findByLogin(connecte.getName()).orElse(null));
        requete.setAttribute(ATTRIBUT, perimetre, RequestAttributes.SCOPE_REQUEST);
        return perimetre;
    }

    /** Seuls les comptes dont les droits se règlent ont une limite : la direction voit tout, les autres n'ont que leurs propres données. */
    boolean limite(Utilisateur utilisateur) {
        return Droit.BASES.contains(utilisateur.getRole()) && limiteRepository.existsByUtilisateurId(utilisateur.getId());
    }

    private Perimetre perimetre(Utilisateur utilisateur) {
        return new Perimetre(utilisateur != null && limite(utilisateur) ? limiteRepository.formations(utilisateur.getId()) : null, limiteRepository, inscriptionRepository);
    }

    /** Vrai si le compte connecté est limité. */
    public boolean limite() {
        return courant().limite();
    }

    /** Vrai si l'un de ces identifiants désigne un enregistrement d'une autre formation que les siennes. */
    public boolean ailleurs(Collection<UUID> ids) {
        Perimetre perimetre = courant();
        return perimetre.limite() && !ids.isEmpty() && limiteRepository.ailleurs(tableau(ids), tableau(perimetre.formations()));
    }

    /** Vide pour un compte sans limite. */
    Optional<Page<Eleve>> etudiants(StatutScolarite statut, String motCle, Pageable pageable) {
        Perimetre perimetre = courant();
        return !perimetre.limite() ? Optional.empty()
                : Optional.of(perimetre.formations().isEmpty() ? Page.empty(pageable) : limiteRepository.etudiants(TenantContext.get(), perimetre.formations(), statut, motCle == null ? "" : motCle, pageable));
    }

    private static String tableau(Collection<UUID> ids) {
        return ids.stream().map(UUID::toString).collect(Collectors.joining(",", "{", "}"));
    }
}
