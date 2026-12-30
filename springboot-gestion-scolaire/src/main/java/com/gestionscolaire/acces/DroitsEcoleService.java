package com.gestionscolaire.acces;

import com.gestionscolaire.acces.DroitsEcoleDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** La direction règle les droits de chaque rôle, puis ouvre ou ferme un droit à une personne, avec une date de fin si elle le veut. */
@Service
@RequiredArgsConstructor
@Transactional
public class DroitsEcoleService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<Role, String> NOMS = Map.of(Role.SECRETARIAT, "Secrétariat", Role.RESPONSABLE_PEDAGOGIQUE, "Responsable pédagogique",
            Role.SURVEILLANCE, "Surveillance générale", Role.ECONOME, "Économe", Role.ENSEIGNANT, "Enseignant");
    /** Un rôle créé ne prend pas le nom d'un rôle que l'application connaît déjà. */
    private static final List<String> NOMS_PRIS = Stream.concat(NOMS.values().stream(), Stream.of("Surveillance", "Administrateur", "Direction", "Parent", "Élève", "Super administrateur")).toList();

    private final DroitsRoleRepository droitsRoleRepository;
    private final RoleAjouteRepository roleAjouteRepository;
    private final DroitCompteRepository droitCompteRepository;
    private final RoleEcoleRepository roleEcoleRepository;
    private final RoleEcoleCompteRepository roleEcoleCompteRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EtablissementRepository etablissementRepository;
    private final SecurityService securityService;
    private final DroitsEcole droitsEcole;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public Set<DroitEcole> moi() {
        exigerEcole();
        return droitsEcole.de(auteur.utilisateur());
    }

    @Transactional(readOnly = true)
    public DroitsEcoleDto vue() {
        exigerEcole();
        UUID ecole = TenantContext.get();
        List<Utilisateur> comptes = utilisateurRepository.findByEtablissementIdAndRoleNot(ecole, Role.SUPER_ADMIN);
        Map<UUID, String> noms = comptes.stream().collect(Collectors.toMap(Utilisateur::getId, DroitsEcoleService::nom));
        List<Utilisateur> personnel = comptes.stream().filter(u -> NOMS.containsKey(u.getRole()) && u.accesOuvert())
                .sorted(Comparator.comparing(Utilisateur::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Utilisateur::getPrenom)).toList();
        Map<UUID, List<RoleAjoute>> ajoutes = roleAjouteRepository.findByEtablissementId(ecole).stream().collect(Collectors.groupingBy(RoleAjoute::getUtilisateurId));
        Map<UUID, List<DroitCompte>> exceptions = droitCompteRepository.findByEtablissementId(ecole).stream().collect(Collectors.groupingBy(DroitCompte::getUtilisateurId));
        List<RoleEcole> crees = roleEcoleRepository.findByEtablissementIdOrderByNom(ecole);
        Map<UUID, List<RoleEcoleCompte>> attribues = roleEcoleCompteRepository.findByEtablissementId(ecole).stream().collect(Collectors.groupingBy(RoleEcoleCompte::getUtilisateurId));
        List<PersonneDto> personnes = personnel.stream().map(u -> new PersonneDto(u.getId(), nom(u), u.getLogin(), u.getRole(),
                attribues.getOrDefault(u.getId(), List.of()).stream().filter(RoleEcoleCompte::isPrincipal).map(RoleEcoleCompte::getRoleId).findFirst().orElse(null),
                ajoutes.getOrDefault(u.getId(), List.of()).stream().map(RoleAjoute::getRole).sorted().toList(),
                attribues.getOrDefault(u.getId(), List.of()).stream().filter(a -> !a.isPrincipal()).map(RoleEcoleCompte::getRoleId).toList(),
                exceptions.getOrDefault(u.getId(), List.of()).stream().sorted(Comparator.comparing(DroitCompte::getDroit)).map(d -> new DroitPersonneDto(d.getDroit(), d.getDroit().getLibelle(),
                        d.isOuvert(), d.getJusquAu(), d.getMotif(), noms.get(d.getAccordeParId()), d.enCours())).toList(),
                List.copyOf(droitsEcole.de(u)))).toList();
        Stream<RoleDroitsDto> bases = DroitEcole.BASES.stream().map(r -> new RoleDroitsDto(null, null, r, List.copyOf(droitsEcole.duRole(ecole, r)),
                droitsRoleRepository.findByEtablissementIdAndRole(ecole, r).isPresent(), personnes.stream().filter(p -> p.role() == r && p.roleCreeId() == null || p.rolesAjoutes().contains(r)).count()));
        Stream<RoleDroitsDto> propres = crees.stream().map(r -> new RoleDroitsDto(r.getId(), r.getNom(), r.getBase(), List.copyOf(r.droits()), false,
                personnes.stream().filter(p -> r.getId().equals(p.roleCreeId()) || p.rolesCreesAjoutes().contains(r.getId())).count()));
        return new DroitsEcoleDto(modules(), Stream.concat(bases, propres).toList(), personnes);
    }

    private static List<ModuleDto> modules() {
        return Arrays.stream(DroitEcole.values()).map(DroitEcole::getModule).distinct().map(m -> new ModuleDto(m, Arrays.stream(DroitEcole.values()).filter(d -> d.getModule().equals(m))
                .map(d -> new DroitDto(d, d.getLibelle(), d.getSuppose())).toList())).toList();
    }

    // --- Rôles ---

    public DroitsEcoleDto regler(Role role, List<DroitEcole> choisis) {
        exigerBase(role);
        UUID ecole = TenantContext.get();
        Set<DroitEcole> avant = droitsEcole.duRole(ecole, role);
        DroitsRole reglage = droitsRoleRepository.findByEtablissementIdAndRole(ecole, role).orElseGet(() -> DroitsRole.builder().role(role).build());
        reglage.donner(choisis);
        droitsRoleRepository.saveAndFlush(reglage);
        auteur.tracer("DROITS_ROLE", "DroitsRole", reglage.getId(), NOMS.get(role), NOMS.get(role) + changements(avant, reglage.droits()));
        return vue();
    }

    public DroitsEcoleDto retablir(Role role) {
        exigerBase(role);
        droitsRoleRepository.findByEtablissementIdAndRole(TenantContext.get(), role).ifPresent(reglage -> {
            droitsRoleRepository.delete(reglage);
            droitsRoleRepository.flush();
            auteur.tracer("DROITS_ROLE_PAR_DEFAUT", "DroitsRole", reglage.getId(), NOMS.get(role) + changements(DroitEcole.parDefaut(role), reglage.droits()), NOMS.get(role) + " : droits par défaut");
        });
        return vue();
    }

    /** id null : crée un rôle propre à l'école. */
    public DroitsEcoleDto enregistrerRole(UUID id, RoleCreeSaisieDto dto) {
        exigerEcole();
        exigerBase(dto.base());
        String nom = dto.nom().trim();
        List<RoleEcole> crees = roleEcoleRepository.findByEtablissementIdOrderByNom(TenantContext.get());
        if (NOMS_PRIS.stream().anyMatch(nom::equalsIgnoreCase) || crees.stream().anyMatch(r -> nom.equalsIgnoreCase(r.getNom()) && !r.getId().equals(id))) {
            throw new RegleGestionException("Un rôle porte déjà ce nom.");
        }
        RoleEcole role = id == null ? RoleEcole.builder().base(dto.base()).build() : roleCree(id);
        String ancien = role.getNom();
        Set<DroitEcole> avant = id == null ? Set.of() : role.droits();
        role.setNom(nom);
        role.donner(dto.droits());
        roleEcoleRepository.saveAndFlush(role);
        auteur.tracer(id == null ? "CREATION_ROLE" : "MODIFICATION_ROLE", "RoleEcole", role.getId(), ancien, nom + changements(avant, role.droits()));
        return vue();
    }

    public DroitsEcoleDto supprimerRole(UUID id) {
        exigerEcole();
        RoleEcole role = roleCree(id);
        List<RoleEcoleCompte> attributions = roleEcoleCompteRepository.findByRoleId(id);
        // Un compte supprimé ne se retrouve plus ici : il ne retient pas le rôle.
        List<Utilisateur> titulaires = utilisateurRepository.findAllById(attributions.stream().map(RoleEcoleCompte::getUtilisateurId).toList());
        if (!titulaires.isEmpty()) {
            throw new RegleGestionException("« " + role.getNom() + " » est encore le rôle de : " + titulaires.stream().map(DroitsEcoleService::nom).sorted().collect(Collectors.joining(", "))
                    + ". Donnez-leur un autre rôle d'abord.");
        }
        roleEcoleCompteRepository.deleteAllInBatch(attributions);
        roleEcoleRepository.delete(role);
        roleEcoleRepository.flush();
        auteur.tracer("SUPPRESSION_ROLE", "RoleEcole", id, role.getNom(), null);
        return vue();
    }

    private RoleEcole roleCree(UUID id) {
        RoleEcole role = roleEcoleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Rôle", id));
        securityService.verifierMemeEtablissement(role.getEtablissementId());
        return role;
    }

    // --- Personnes ---

    /** Remplace les rôles qui s'ajoutent à celui du compte. */
    public DroitsEcoleDto ajouterRoles(UUID utilisateurId, List<Role> roles, List<UUID> crees) {
        Utilisateur u = compte(utilisateurId);
        roles.forEach(DroitsEcoleService::exigerBase);
        List<RoleAjoute> actuels = roleAjouteRepository.findByUtilisateurId(utilisateurId);
        List<RoleEcoleCompte> attribues = roleEcoleCompteRepository.findByUtilisateurId(utilisateurId);
        Optional<UUID> principal = attribues.stream().filter(RoleEcoleCompte::isPrincipal).map(RoleEcoleCompte::getRoleId).findFirst();
        List<RoleEcoleCompte> creesActuels = attribues.stream().filter(a -> !a.isPrincipal()).toList();
        String avant = decrire(actuels.stream().map(RoleAjoute::getRole).toList(), creesActuels.stream().map(a -> roleCree(a.getRoleId())).toList());
        // Avec un rôle créé, le compte n'a pas les droits de son type de compte : on peut les lui ajouter.
        List<Role> voulus = roles.stream().distinct().filter(r -> r != u.getRole() || principal.isPresent()).sorted().toList();
        List<RoleEcole> creesVoulus = crees.stream().distinct().filter(id -> !principal.equals(Optional.of(id))).map(this::roleCree).toList();
        roleAjouteRepository.deleteAllInBatch(actuels);
        roleEcoleCompteRepository.deleteAllInBatch(creesActuels);
        roleAjouteRepository.saveAllAndFlush(voulus.stream().map(r -> RoleAjoute.builder().utilisateurId(utilisateurId).role(r).build()).toList());
        roleEcoleCompteRepository.saveAllAndFlush(creesVoulus.stream().map(r -> RoleEcoleCompte.builder().utilisateurId(utilisateurId).roleId(r.getId()).build()).toList());
        auteur.tracer("ROLES_AJOUTES", "Utilisateur", utilisateurId, u.getLogin() + " : " + avant, u.getLogin() + " : " + decrire(voulus, creesVoulus));
        return vue();
    }

    /** Une exception déjà faite sur ce droit est remplacée. */
    public DroitsEcoleDto excepter(UUID utilisateurId, DroitPersonneSaisieDto dto) {
        Utilisateur u = compte(utilisateurId);
        if (dto.jusquAu() != null && dto.jusquAu().isBefore(LocalDate.now())) {
            throw new RegleGestionException("Le dernier jour ne peut pas être déjà passé.");
        }
        if (!dto.ouvert() && u.getRole() == Role.ENSEIGNANT && roleAjouteRepository.findByUtilisateurId(utilisateurId).isEmpty()
                && roleEcoleCompteRepository.findByUtilisateurId(utilisateurId).isEmpty()) {
            throw new RegleGestionException("Ce droit n'est pas ouvert à cet enseignant : il n'y a rien à fermer.");
        }
        DroitCompte d = droitCompteRepository.findByUtilisateurIdAndDroit(utilisateurId, dto.droit()).orElse(null);
        String avant = d == null ? null : decrire(u, d);
        if (d == null) {
            if (droitsEcole.de(u).contains(dto.droit()) == dto.ouvert()) {
                throw new RegleGestionException(nom(u) + (dto.ouvert() ? " a déjà ce droit." : " n'a déjà pas ce droit."));
            }
            d = DroitCompte.builder().utilisateurId(utilisateurId).droit(dto.droit()).build();
        }
        d.setOuvert(dto.ouvert());
        d.setJusquAu(dto.jusquAu());
        d.setMotif(dto.motif().trim());
        d.setAccordeParId(auteur.id());
        d.setAccordeLe(LocalDateTime.now());
        droitCompteRepository.saveAndFlush(d);
        auteur.tracer(dto.ouvert() ? "OUVERTURE_DROIT" : "FERMETURE_DROIT", "Utilisateur", utilisateurId, avant, decrire(u, d));
        return vue();
    }

    public DroitsEcoleDto retirer(UUID utilisateurId, DroitEcole droit) {
        Utilisateur u = compte(utilisateurId);
        DroitCompte d = droitCompteRepository.findByUtilisateurIdAndDroit(utilisateurId, droit).orElseThrow(() -> new ResourceNotFoundException("Droit", utilisateurId));
        droitCompteRepository.delete(d);
        droitCompteRepository.flush();
        auteur.tracer("RETOUR_DROITS_DU_ROLE", "Utilisateur", utilisateurId, decrire(u, d), null);
        return vue();
    }

    // --- Aides ---

    /** Une université a ses propres droits : cette adresse n'existe pas pour elle. */
    private void exigerEcole() {
        if (!etablissementRepository.findById(TenantContext.get()).map(droitsEcole::concerne).orElse(false)) {
            throw new ResourceNotFoundException("Page introuvable.");
        }
    }

    private Utilisateur compte(UUID id) {
        exigerEcole();
        Utilisateur u = utilisateurRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
        securityService.verifierMemeEtablissement(u.getEtablissementId());
        if (!NOMS.containsKey(u.getRole())) {
            throw new RegleGestionException(u.getRole() == Role.ADMINISTRATEUR ? "La direction a déjà tous les droits." : "Les droits se règlent pour le personnel de l'école.");
        }
        return u;
    }

    private static void exigerBase(Role role) {
        if (!DroitEcole.BASES.contains(role)) {
            throw new RegleGestionException("Les droits de ce rôle ne se règlent pas.");
        }
    }

    private static String nom(Utilisateur u) {
        return u.getPrenom() + " " + u.getNom();
    }

    private static String decrire(List<Role> roles, List<RoleEcole> crees) {
        String noms = Stream.concat(roles.stream().map(NOMS::get), crees.stream().map(RoleEcole::getNom)).collect(Collectors.joining(", "));
        return noms.isEmpty() ? "aucun autre rôle" : "aussi " + noms;
    }

    private static String decrire(Utilisateur u, DroitCompte d) {
        return u.getLogin() + " : " + d.getDroit().getLibelle() + (d.isOuvert() ? ", ouvert" : ", fermé") + (d.getJusquAu() == null ? "" : " jusqu'au " + d.getJusquAu().format(DATE)) + " (" + d.getMotif() + ")";
    }

    private static String changements(Set<DroitEcole> avant, Set<DroitEcole> apres) {
        return lister(". Ajouté : ", apres, avant) + lister(". Retiré : ", avant, apres);
    }

    private static String lister(String debut, Collection<DroitEcole> droits, Collection<DroitEcole> sauf) {
        String liste = droits.stream().filter(d -> !sauf.contains(d)).map(DroitEcole::getLibelle).collect(Collectors.joining(" ; "));
        return liste.isEmpty() ? "" : debut + liste;
    }
}
