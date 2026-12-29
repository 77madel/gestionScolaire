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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** La direction règle les droits de chaque rôle, puis ouvre ou ferme un droit à une personne, avec une date de fin si elle le veut. */
@Service
@RequiredArgsConstructor
@Transactional
public class DroitsEcoleService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<Role, String> NOMS = Map.of(Role.SECRETARIAT, "Secrétariat", Role.RESPONSABLE_PEDAGOGIQUE, "Responsable pédagogique",
            Role.SURVEILLANCE, "Surveillance générale", Role.ECONOME, "Économe", Role.ENSEIGNANT, "Enseignant");

    private final DroitsRoleRepository droitsRoleRepository;
    private final RoleAjouteRepository roleAjouteRepository;
    private final DroitCompteRepository droitCompteRepository;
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
        List<PersonneDto> personnes = personnel.stream().map(u -> new PersonneDto(u.getId(), nom(u), u.getLogin(), u.getRole(),
                ajoutes.getOrDefault(u.getId(), List.of()).stream().map(RoleAjoute::getRole).sorted().toList(),
                exceptions.getOrDefault(u.getId(), List.of()).stream().sorted(Comparator.comparing(DroitCompte::getDroit)).map(d -> new DroitPersonneDto(d.getDroit(), d.getDroit().getLibelle(),
                        d.isOuvert(), d.getJusquAu(), d.getMotif(), noms.get(d.getAccordeParId()), d.enCours())).toList(),
                List.copyOf(droitsEcole.de(u)))).toList();
        return new DroitsEcoleDto(modules(), DroitEcole.BASES.stream().map(r -> new RoleDroitsDto(r, List.copyOf(droitsEcole.duRole(ecole, r)),
                droitsRoleRepository.findByEtablissementIdAndRole(ecole, r).isPresent(), personnes.stream().filter(p -> p.role() == r || p.rolesAjoutes().contains(r)).count())).toList(), personnes);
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

    // --- Personnes ---

    public DroitsEcoleDto ajouterRoles(UUID utilisateurId, List<Role> roles) {
        Utilisateur u = compte(utilisateurId);
        roles.forEach(DroitsEcoleService::exigerBase);
        List<RoleAjoute> actuels = roleAjouteRepository.findByUtilisateurId(utilisateurId);
        String avant = decrire(actuels.stream().map(RoleAjoute::getRole).toList());
        roleAjouteRepository.deleteAllInBatch(actuels);
        List<Role> voulus = roles.stream().distinct().filter(r -> r != u.getRole()).sorted().toList();
        roleAjouteRepository.saveAllAndFlush(voulus.stream().map(r -> RoleAjoute.builder().utilisateurId(utilisateurId).role(r).build()).toList());
        auteur.tracer("ROLES_AJOUTES", "Utilisateur", utilisateurId, u.getLogin() + " : " + avant, u.getLogin() + " : " + decrire(voulus));
        return vue();
    }

    /** Une exception déjà faite sur ce droit est remplacée. */
    public DroitsEcoleDto excepter(UUID utilisateurId, DroitPersonneSaisieDto dto) {
        Utilisateur u = compte(utilisateurId);
        if (dto.jusquAu() != null && dto.jusquAu().isBefore(LocalDate.now())) {
            throw new RegleGestionException("Le dernier jour ne peut pas être déjà passé.");
        }
        if (!dto.ouvert() && u.getRole() == Role.ENSEIGNANT && roleAjouteRepository.findByUtilisateurId(utilisateurId).isEmpty()) {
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

    private static String decrire(List<Role> roles) {
        return roles.isEmpty() ? "aucun autre rôle" : "aussi " + roles.stream().map(NOMS::get).collect(Collectors.joining(", "));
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
