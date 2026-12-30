package com.gestionscolaire.acces;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Droits d'un compte d'école, relus à chaque requête : un changement s'applique tout de suite. Pour le secrétariat, la pédagogie, la
 * surveillance et l'économe, tout ce qui n'est pas ouvert est fermé. Un enseignant garde les règles de SecurityConfig, plus ce qu'on lui ouvre.
 */
@Component
@RequiredArgsConstructor
public class DroitsEcole implements ReglesAcces {

    /** Qui ouvre une adresse : un droit, tout le personnel, ou personne (droit null et commune false). */
    record Adresse(Set<String> methodes, PathPattern chemin, DroitEcole droit, boolean commune) {
    }

    private static final Set<Role> REGLABLES = EnumSet.of(Role.ENSEIGNANT, DroitEcole.BASES.toArray(Role[]::new));
    /** L'administrateur ne connaît jamais le mot de passe d'une autre personne : il lui renvoie un code ou un lien. */
    private static final PathPattern MOT_DE_PASSE_D_UN_AUTRE = PathPatternParser.defaultInstance.parse("/api/utilisateurs/*/mot-de-passe");
    /** Règles 25 et 26 du cahier : un enseignant ne voit ni le dossier de la famille, ni ses finances. */
    private static final Set<DroitEcole> FERMES_AUX_ENSEIGNANTS = EnumSet.of(DroitEcole.ELEVES_DOSSIER, DroitEcole.DOCUMENTS_DELIVRER, DroitEcole.INSCRIRE, DroitEcole.ELEVES_SUPPRIMER, DroitEcole.ELEVES_EXPORTER, DroitEcole.SORTIES_GERER,
            DroitEcole.PAIEMENTS_ENCAISSER, DroitEcole.PAIEMENTS_ENSEMBLE, DroitEcole.TARIFS_GERER, DroitEcole.CAISSES_CONTROLER, DroitEcole.DEPENSES);
    private static final List<Adresse> ADRESSES = lireAdresses();

    private final UtilisateurRepository utilisateurRepository;
    private final DroitsRoleRepository droitsRoleRepository;
    private final RoleAjouteRepository roleAjouteRepository;
    private final DroitCompteRepository droitCompteRepository;
    private final RoleEcoleRepository roleEcoleRepository;
    private final RoleEcoleCompteRepository roleEcoleCompteRepository;

    @Override
    public boolean concerne(Etablissement etablissement) {
        return !etablissement.getProfil().moduleActif(Module.LMD);
    }

    @Override
    public String nom() {
        return "école";
    }

    @Override
    public int longueurMotDePasse() {
        return 0;
    }

    @Override
    public Set<UUID> comptesSensibles(UUID etablissementId) {
        return Set.of();
    }

    /** Les entrées qui valent pour cette adresse : celles du motif le plus précis. Vide si personne ne l'a prévue. */
    static List<Adresse> pour(String methode, String chemin) {
        PathContainer adresse = PathContainer.parsePath(chemin);
        // Spring répond à HEAD avec la méthode GET du contrôleur.
        String lue = "HEAD".equals(methode) ? "GET" : methode;
        List<Adresse> possibles = ADRESSES.stream().filter(a -> a.methodes().contains(lue) && a.chemin().matches(adresse)).toList();
        return possibles.stream().map(Adresse::chemin).min(PathPattern.SPECIFICITY_COMPARATOR)
                .map(precis -> possibles.stream().filter(a -> a.chemin().equals(precis)).toList()).orElse(List.of());
    }

    @Override
    public Optional<Boolean> autorise(String login, String methode, String chemin) {
        Utilisateur utilisateur = utilisateurRepository.findByLogin(login).orElse(null);
        if (utilisateur == null) {
            return Optional.empty();
        }
        if ("POST".equals(methode) && MOT_DE_PASSE_D_UN_AUTRE.matches(PathContainer.parsePath(chemin))) {
            return Optional.of(false);
        }
        if (!REGLABLES.contains(utilisateur.getRole())) {
            return Optional.empty();
        }
        List<Adresse> adresses = pour(methode, chemin);
        if (utilisateur.getRole() == Role.ENSEIGNANT) {
            return ouverte(adresses, de(utilisateur)) ? Optional.of(true)
                    : adresses.stream().anyMatch(a -> FERMES_AUX_ENSEIGNANTS.contains(a.droit())) ? Optional.of(false) : Optional.empty();
        }
        return Optional.of(adresses.stream().anyMatch(Adresse::commune) || ouverte(adresses, de(utilisateur)));
    }

    private static boolean ouverte(List<Adresse> adresses, Set<DroitEcole> droits) {
        return adresses.stream().anyMatch(a -> a.droit() != null && droits.contains(a.droit()));
    }

    /** La direction a tous les droits. Pour un enseignant : seulement ceux qu'on lui a ajoutés. */
    public Set<DroitEcole> de(Utilisateur utilisateur) {
        if (utilisateur.getRole() == Role.ADMINISTRATEUR) {
            return EnumSet.allOf(DroitEcole.class);
        }
        Set<DroitEcole> droits = EnumSet.noneOf(DroitEcole.class);
        if (!REGLABLES.contains(utilisateur.getRole())) {
            return droits;
        }
        List<RoleEcoleCompte> attribues = roleEcoleCompteRepository.findByUtilisateurId(utilisateur.getId());
        Optional<RoleEcole> principal = roles(attribues, true).filter(r -> r.getBase() == utilisateur.getRole()).findFirst();
        droits.addAll(principal.map(RoleEcole::droits).orElseGet(() -> duRole(utilisateur.getEtablissementId(), utilisateur.getRole())));
        roles(attribues, false).forEach(r -> droits.addAll(r.droits()));
        roleAjouteRepository.findByUtilisateurId(utilisateur.getId()).forEach(r -> droits.addAll(duRole(utilisateur.getEtablissementId(), r.getRole())));
        List<DroitCompte> siens = droitCompteRepository.findByUtilisateurId(utilisateur.getId()).stream().filter(DroitCompte::enCours).toList();
        droits.addAll(DroitEcole.completer(droits(siens, true)));
        DroitEcole.retirer(droits, droits(siens, false));
        return droits;
    }

    private Stream<RoleEcole> roles(List<RoleEcoleCompte> attribues, boolean principal) {
        return attribues.stream().filter(a -> a.isPrincipal() == principal).flatMap(a -> roleEcoleRepository.findById(a.getRoleId()).stream());
    }

    @Override
    public List<RoleCree> rolesCrees(UUID etablissementId) {
        return roleEcoleRepository.findByEtablissementIdOrderByNom(etablissementId).stream().map(r -> new RoleCree(r.getId(), r.getNom(), r.getBase())).toList();
    }

    @Override
    public Map<UUID, RoleCree> rolesPrincipaux(UUID etablissementId) {
        Map<UUID, RoleCree> roles = rolesCrees(etablissementId).stream().collect(Collectors.toMap(RoleCree::id, Function.identity()));
        return roleEcoleCompteRepository.findByEtablissementId(etablissementId).stream().filter(RoleEcoleCompte::isPrincipal)
                .collect(Collectors.toMap(RoleEcoleCompte::getUtilisateurId, a -> roles.get(a.getRoleId())));
    }

    @Override
    public void donnerRole(Utilisateur utilisateur, UUID roleId) {
        List<RoleEcoleCompte> siens = roleEcoleCompteRepository.findByUtilisateurId(utilisateur.getId());
        roleEcoleCompteRepository.deleteAllInBatch(siens.stream().filter(a -> a.isPrincipal() || a.getRoleId().equals(roleId)).toList());
        if (roleId != null) {
            roleEcoleCompteRepository.saveAndFlush(RoleEcoleCompte.builder().utilisateurId(utilisateur.getId()).roleId(roleId).principal(true).build());
        }
    }

    private static List<DroitEcole> droits(List<DroitCompte> siens, boolean ouvert) {
        return siens.stream().filter(d -> d.isOuvert() == ouvert).map(DroitCompte::getDroit).toList();
    }

    Set<DroitEcole> duRole(UUID etablissementId, Role role) {
        return !DroitEcole.BASES.contains(role) ? Set.of()
                : droitsRoleRepository.findByEtablissementIdAndRole(etablissementId, role).map(DroitsRole::droits).orElseGet(() -> DroitEcole.parDefaut(role));
    }

    /** L'enseignant et l'économe ne voient d'un élève que ce qu'il faut pour le reconnaître (règle 25 du cahier). */
    @Override
    public boolean identiteSeule(Utilisateur utilisateur) {
        return REGLABLES.contains(utilisateur.getRole()) && !de(utilisateur).contains(DroitEcole.ELEVES_DOSSIER);
    }

    private static List<Adresse> lireAdresses() {
        List<Adresse> adresses = new ArrayList<>();
        for (DroitEcole droit : DroitEcole.values()) {
            lire(adresses, droit.getAdresses(), droit, false);
        }
        lire(adresses, DroitEcole.COMMUNES, null, true);
        lire(adresses, DroitEcole.RESERVEES, null, false);
        return adresses;
    }

    private static void lire(List<Adresse> adresses, Collection<String> textes, DroitEcole droit, boolean commune) {
        for (String texte : textes) {
            String[] parties = texte.split(" ", 2);
            adresses.add(new Adresse(Set.of(parties[0].split("\\|")), PathPatternParser.defaultInstance.parse(parties[1]), droit, commune));
        }
    }
}
