package com.gestionscolaire.universite.service;

import com.gestionscolaire.acces.ReglesAcces;
import com.gestionscolaire.acces.RoleCree;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.universite.model.RoleCompte;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.repository.RoleCompteRepository;
import com.gestionscolaire.universite.repository.RoleUniversiteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Sécurité propre à une université (EF-SEC-01 à 08). */
@Component
@RequiredArgsConstructor
class ReglesAccesUniversite implements ReglesAcces {

    /** Un garant n'atteint rien d'autre : le reste du socle montrerait la fiche et les listes de l'établissement (EF-POR-03). */
    private static final List<String> ADRESSES_GARANT = List.of("/api/universite/garant/", "/api/mon-compte", "/api/auth/", "/api/public/", "/api/etablissement/profil", "/api/espace-eleve/notifications");
    /** Une université change l'identité dans le dossier, qui en garde l'historique ; un étudiant ne se supprime pas, son dossier se réunit à un autre ou s'archive. */
    private static final Pattern FICHE_ECOLE = Pattern.compile("/api/eleves/[^/]+(/restaurer)?/?");
    private static final int LONGUEUR_MOT_DE_PASSE = 12;

    private final DroitsCompte droitsCompte;
    private final PerimetreCompte perimetreCompte;
    private final JuryRepository juryRepository;
    private final RoleUniversiteRepository roleRepository;
    private final RoleCompteRepository roleCompteRepository;
    private final DroitsService droitsService;

    @Override
    public boolean concerne(Etablissement etablissement) {
        return etablissement.getProfil().moduleActif(Module.LMD);
    }

    @Override
    public String nom() {
        return "université";
    }

    @Override
    public int longueurMotDePasse() {
        return LONGUEUR_MOT_DE_PASSE;
    }

    @Override
    public Set<UUID> comptesSensibles(UUID etablissementId) {
        return new HashSet<>(juryRepository.membresDeJury(etablissementId));
    }

    @Override
    public Optional<Boolean> autorise(String login, String methode, String chemin) {
        if (!"GET".equals(methode) && FICHE_ECOLE.matcher(chemin).matches()) {
            return Optional.of(false);
        }
        return garantConnecte() && ADRESSES_GARANT.stream().noneMatch(chemin::startsWith) ? Optional.of(false) : droitsCompte.decider(login, methode, chemin);
    }

    private static boolean garantConnecte() {
        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + Role.PARENT));
    }

    @Override
    public Optional<Page<Eleve>> elevesVisibles(StatutScolarite statut, String motCle, Pageable pageable) {
        return perimetreCompte.etudiants(statut, motCle, pageable);
    }

    @Override
    public List<RoleCree> rolesCrees(UUID etablissementId) {
        return roleRepository.findByEtablissementIdOrderByNom(etablissementId).stream().filter(r -> r.getNom() != null).map(r -> new RoleCree(r.getId(), r.getNom(), r.getBase())).toList();
    }

    @Override
    public Map<UUID, RoleCree> rolesPrincipaux(UUID etablissementId) {
        Map<UUID, RoleCree> roles = rolesCrees(etablissementId).stream().collect(Collectors.toMap(RoleCree::id, Function.identity()));
        return roleCompteRepository.findByEtablissementId(etablissementId).stream().filter(a -> roles.containsKey(a.getRoleId()))
                .collect(Collectors.toMap(RoleCompte::getUtilisateurId, a -> roles.get(a.getRoleId())));
    }

    @Override
    public void donnerRole(Utilisateur utilisateur, UUID roleId) {
        droitsService.donnerRole(utilisateur.getId(), roleId);
    }
}
