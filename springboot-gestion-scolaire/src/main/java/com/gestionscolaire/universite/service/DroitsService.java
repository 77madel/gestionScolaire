package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.model.DroitTemporaire;
import com.gestionscolaire.universite.model.LimiteCompte;
import com.gestionscolaire.universite.model.RoleCompte;
import com.gestionscolaire.universite.model.RoleUniversite;
import com.gestionscolaire.universite.repository.DroitTemporaireRepository;
import com.gestionscolaire.universite.repository.LimiteCompteRepository;
import com.gestionscolaire.universite.repository.RoleCompteRepository;
import com.gestionscolaire.universite.repository.RoleUniversiteRepository;
import com.gestionscolaire.universite.web.DroitsDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.gestionscolaire.universite.web.DroitsDtos.PerimetreDto;

/** La direction compose les rôles de la scolarité et des responsables pédagogiques, et donne des droits temporaires (EF-SEC-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class DroitsService {

    private static final int DUREE_MAX_MOIS = 12;
    private static final Map<Role, String> NOMS_BASES = Map.of(Role.SECRETARIAT, "Scolarité", Role.RESPONSABLE_PEDAGOGIQUE, "Responsable pédagogique");

    private final RoleUniversiteRepository roleRepository;
    private final RoleCompteRepository roleCompteRepository;
    private final DroitTemporaireRepository temporaireRepository;
    private final LimiteCompteRepository limiteRepository;
    private final StructureService structureService;
    private final UtilisateurRepository utilisateurRepository;
    private final SecurityService securityService;
    private final DroitsCompte droitsCompte;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public Set<Droit> mesDroits() {
        return droitsCompte.de(contexte.utilisateur());
    }

    @Transactional(readOnly = true)
    public DroitsDto vue() {
        UUID etablissement = TenantContext.get();
        List<Utilisateur> comptes = utilisateurRepository.findByEtablissementIdAndRoleNot(etablissement, Role.SUPER_ADMIN).stream()
                .filter(u -> Boolean.TRUE.equals(u.getStatutActif()) && Droit.BASES.contains(u.getRole()))
                .sorted(Comparator.comparing(Utilisateur::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Utilisateur::getPrenom)).toList();
        List<RoleUniversite> roles = roleRepository.findByEtablissementIdOrderByNom(etablissement);
        Map<UUID, Role> bases = roles.stream().filter(r -> r.getNom() != null).collect(Collectors.toMap(RoleUniversite::getId, RoleUniversite::getBase));
        Map<UUID, UUID> attributions = roleCompteRepository.findByEtablissementId(etablissement).stream().collect(Collectors.toMap(RoleCompte::getUtilisateurId, RoleCompte::getRoleId));
        Map<UUID, List<LimiteCompte>> limites = limiteRepository.findByEtablissementId(etablissement).stream().collect(Collectors.groupingBy(LimiteCompte::getUtilisateurId));
        List<CompteDroitsDto> presentes = comptes.stream().map(u -> {
            UUID role = attributions.get(u.getId());
            List<LimiteCompte> siennes = limites.getOrDefault(u.getId(), List.of());
            return new CompteDroitsDto(u.getId(), nom(u), u.getLogin(), u.getRole(), role != null && bases.get(role) == u.getRole() ? role : null,
                    siennes.stream().map(LimiteCompte::getUniteId).filter(Objects::nonNull).toList(), siennes.stream().map(LimiteCompte::getFormationId).filter(Objects::nonNull).toList());
        }).toList();
        return new DroitsDto(modules(), roles(roles, presentes), presentes, temporaires(etablissement));
    }

    private static List<ModuleDroitsDto> modules() {
        return Arrays.stream(Droit.values()).map(Droit::getModule).distinct().map(m -> new ModuleDroitsDto(m, Arrays.stream(Droit.values()).filter(d -> d.getModule().equals(m))
                .map(d -> new DroitDto(d, d.getLibelle(), d.getSuppose(), Droit.TOUTE_UNIVERSITE.contains(d))).toList())).toList();
    }

    private static List<RoleDto> roles(List<RoleUniversite> roles, List<CompteDroitsDto> comptes) {
        List<RoleDto> dtos = new ArrayList<>();
        for (Role base : List.of(Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE)) {
            RoleUniversite regle = roles.stream().filter(r -> r.getNom() == null && r.getBase() == base).findFirst().orElse(null);
            dtos.add(new RoleDto(regle == null ? null : regle.getId(), base, null, List.copyOf(regle == null ? Droit.parDefaut(base) : regle.droits()),
                    comptes.stream().filter(c -> c.base() == base && c.roleId() == null).count()));
        }
        roles.stream().filter(r -> r.getNom() != null).map(r -> new RoleDto(r.getId(), r.getBase(), r.getNom(), List.copyOf(r.droits()),
                comptes.stream().filter(c -> r.getId().equals(c.roleId())).count())).forEach(dtos::add);
        return dtos;
    }

    private List<DroitTemporaireDto> temporaires(UUID etablissement) {
        List<DroitTemporaire> temporaires = temporaireRepository.findByEtablissementIdOrderByJusquAu(etablissement);
        Map<UUID, Utilisateur> titulaires = utilisateurRepository.findAllById(temporaires.stream().map(DroitTemporaire::getUtilisateurId).distinct().toList()).stream()
                .collect(Collectors.toMap(Utilisateur::getId, Function.identity()));
        LocalDate aujourdHui = LocalDate.now();
        return temporaires.stream().filter(t -> titulaires.containsKey(t.getUtilisateurId())).map(t -> new DroitTemporaireDto(t.getId(), t.getUtilisateurId(),
                nom(titulaires.get(t.getUtilisateurId())), t.getDroit().getLibelle(), t.getJusquAu(), t.getMotif(), !t.getJusquAu().isBefore(aujourdHui))).toList();
    }

    // --- Rôles ---

    public DroitsDto enregistrer(RoleSaisieDto dto) {
        contexte.verrouiller("ROLES");
        exigerBase(dto.base());
        String nom = dto.nom() == null || dto.nom().isBlank() ? null : dto.nom().trim();
        RoleUniversite role = dto.id() != null ? role(dto.id())
                : nom == null ? roleRepository.findByEtablissementIdAndBaseAndNomIsNull(TenantContext.get(), dto.base()).orElse(null) : null;
        if (dto.id() != null && (role.getNom() == null) != (nom == null)) {
            throw new RegleGestionException(nom == null ? "Donnez un nom à ce rôle." : "Un rôle de base garde son nom.");
        }
        if (nom != null && (NOMS_BASES.values().stream().anyMatch(nom::equalsIgnoreCase) || roleRepository.findByEtablissementIdOrderByNom(TenantContext.get()).stream()
                .anyMatch(r -> nom.equalsIgnoreCase(r.getNom()) && !r.getId().equals(dto.id())))) {
            throw new RegleGestionException("Un rôle porte déjà ce nom.");
        }
        Set<Droit> avant = role == null ? nom == null ? Droit.parDefaut(dto.base()) : EnumSet.noneOf(Droit.class) : role.droits();
        String action = role == null && nom != null ? "CREATION_ROLE" : "MODIFICATION_ROLE";
        String ancien = role == null ? null : nommer(role);
        if (role == null) {
            role = RoleUniversite.builder().base(dto.base()).build();
        }
        role.setNom(nom);
        role.donner(dto.droits());
        roleRepository.saveAndFlush(role);
        contexte.tracer(action, "RoleUniversite", role.getId(), ancien, nommer(role) + changements(avant, role.droits()));
        return vue();
    }

    /** Supprime un rôle composé, ou rend à un rôle de base ses droits par défaut. */
    public DroitsDto supprimer(UUID id) {
        contexte.verrouiller("ROLES");
        RoleUniversite role = role(id);
        List<RoleCompte> attributions = roleCompteRepository.findByRoleId(id);
        // Un compte supprimé ne se retrouve plus ici : il ne retient pas le rôle.
        List<Utilisateur> titulaires = utilisateurRepository.findAllById(attributions.stream().map(RoleCompte::getUtilisateurId).toList());
        if (!titulaires.isEmpty()) {
            throw new RegleGestionException("« " + role.getNom() + " » est encore le rôle de : " + titulaires.stream().map(DroitsService::nom).sorted().collect(Collectors.joining(", "))
                    + ". Donnez-leur un autre rôle d'abord.");
        }
        roleCompteRepository.deleteAllInBatch(attributions);
        roleRepository.delete(role);
        roleRepository.flush();
        contexte.tracer(role.getNom() == null ? "RETOUR_DROITS_DEFAUT" : "SUPPRESSION_ROLE", "RoleUniversite", id, nommer(role), null);
        return vue();
    }

    // --- Comptes ---

    public DroitsDto attribuer(UUID utilisateurId, UUID roleId) {
        contexte.verrouiller("ROLES");
        Utilisateur u = compte(utilisateurId);
        RoleCompte actuel = roleCompteRepository.findById(utilisateurId).orElse(null);
        String avant = actuel == null ? NOMS_BASES.get(u.getRole()) : nommer(role(actuel.getRoleId()));
        if (roleId != null && (role(roleId).getNom() == null || role(roleId).getBase() != u.getRole())) {
            throw new RegleGestionException("Ce rôle ne convient pas à ce compte : il part d'un autre rôle de base.");
        }
        donnerRole(utilisateurId, roleId);
        contexte.tracer("ATTRIBUTION_ROLE", "Utilisateur", utilisateurId, u.getLogin() + " : " + avant, u.getLogin() + " : " + (roleId == null ? NOMS_BASES.get(u.getRole()) : nommer(role(roleId))));
        return vue();
    }

    /** Sans contrôle ni trace : l'appelant s'en charge. */
    void donnerRole(UUID utilisateurId, UUID roleId) {
        RoleCompte actuel = roleCompteRepository.findById(utilisateurId).orElse(null);
        if (roleId != null) {
            RoleCompte attribution = actuel == null ? RoleCompte.builder().utilisateurId(utilisateurId).build() : actuel;
            attribution.setRoleId(roleId);
            roleCompteRepository.save(attribution);
        } else if (actuel != null) {
            roleCompteRepository.delete(actuel);
        }
        roleCompteRepository.flush();
    }

    /** Remplace le périmètre du compte. Une unité comprend ses départements et leurs formations. */
    public DroitsDto limiter(UUID utilisateurId, PerimetreDto dto) {
        contexte.verrouiller("ROLES");
        Utilisateur u = compte(utilisateurId);
        List<LimiteCompte> actuelles = limiteRepository.findByUtilisateurId(utilisateurId);
        String avant = decrire(actuelles);
        List<LimiteCompte> nouvelles = new ArrayList<>();
        dto.unites().forEach(id -> nouvelles.add(LimiteCompte.builder().utilisateurId(utilisateurId).uniteId(structureService.unite(id).getId()).build()));
        dto.formations().forEach(id -> nouvelles.add(LimiteCompte.builder().utilisateurId(utilisateurId).formationId(structureService.formation(id).getId()).build()));
        limiteRepository.deleteAllInBatch(actuelles);
        limiteRepository.saveAllAndFlush(nouvelles);
        contexte.tracer("PERIMETRE_COMPTE", "Utilisateur", utilisateurId, u.getLogin() + " : " + avant, u.getLogin() + " : " + decrire(nouvelles));
        return vue();
    }

    @Transactional(readOnly = true)
    public List<String> monPerimetre() {
        return contexte.perimetre().limite() ? intitules(limiteRepository.findByUtilisateurId(contexte.utilisateurId())) : List.of();
    }

    private List<String> intitules(List<LimiteCompte> limites) {
        return limites.stream().map(l -> l.getUniteId() == null ? structureService.formation(l.getFormationId()).getIntitule() : structureService.unite(l.getUniteId()).getIntitule())
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private String decrire(List<LimiteCompte> limites) {
        return limites.isEmpty() ? "toute l'université" : String.join(" ; ", intitules(limites));
    }

    // --- Droits temporaires ---

    /** Un droit déjà donné change de date et de motif. */
    public DroitsDto donner(DroitTemporaireSaisieDto dto) {
        Utilisateur u = compte(dto.utilisateurId());
        LocalDate aujourdHui = LocalDate.now();
        if (dto.jusquAu().isBefore(aujourdHui) || dto.jusquAu().isAfter(aujourdHui.plusMonths(DUREE_MAX_MOIS))) {
            throw new RegleGestionException("Le dernier jour doit être entre aujourd'hui et dans " + DUREE_MAX_MOIS + " mois.");
        }
        contexte.verrouiller("DROIT_TEMPORAIRE");
        DroitTemporaire t = temporaireRepository.findByUtilisateurIdAndDroit(u.getId(), dto.droit()).orElse(null);
        String avant = t == null ? null : decrire(u, t);
        if (t == null) {
            if (Droit.TOUTE_UNIVERSITE.contains(dto.droit()) && limiteRepository.existsByUtilisateurId(u.getId())) {
                throw new RegleGestionException("Ce droit porte sur toute l'université, et " + nom(u) + " n'en voit qu'une partie.");
            }
            if (droitsCompte.de(u).contains(dto.droit())) {
                throw new RegleGestionException(nom(u) + " a déjà ce droit.");
            }
            t = DroitTemporaire.builder().utilisateurId(u.getId()).droit(dto.droit()).build();
        }
        t.setJusquAu(dto.jusquAu());
        t.setMotif(dto.motif().trim());
        temporaireRepository.saveAndFlush(t);
        contexte.tracer("DROIT_TEMPORAIRE", "DroitTemporaire", t.getId(), avant, decrire(u, t));
        return vue();
    }

    public DroitsDto retirer(UUID id) {
        DroitTemporaire t = temporaireRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Droit temporaire", id));
        securityService.verifierMemeEtablissement(t.getEtablissementId());
        Utilisateur u = utilisateurRepository.findById(t.getUtilisateurId()).orElseThrow();
        temporaireRepository.delete(t);
        temporaireRepository.flush();
        contexte.tracer("RETRAIT_DROIT_TEMPORAIRE", "DroitTemporaire", id, decrire(u, t), null);
        return vue();
    }

    // --- Aides ---

    private RoleUniversite role(UUID id) {
        RoleUniversite role = roleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Rôle", id));
        securityService.verifierMemeEtablissement(role.getEtablissementId());
        return role;
    }

    private Utilisateur compte(UUID id) {
        Utilisateur u = utilisateurRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
        securityService.verifierMemeEtablissement(u.getEtablissementId());
        exigerBase(u.getRole());
        return u;
    }

    private static void exigerBase(Role role) {
        if (!Droit.BASES.contains(role)) {
            throw new RegleGestionException("Les droits se règlent pour la scolarité et les responsables pédagogiques.");
        }
    }

    private static String nommer(RoleUniversite role) {
        return Objects.requireNonNullElse(role.getNom(), NOMS_BASES.get(role.getBase()));
    }

    private static String nom(Utilisateur u) {
        return u.getPrenom() + " " + u.getNom();
    }

    private static String changements(Set<Droit> avant, Set<Droit> apres) {
        return lister(". Ajouté : ", apres, avant) + lister(". Retiré : ", avant, apres);
    }

    private static String lister(String debut, Collection<Droit> droits, Collection<Droit> sauf) {
        String liste = droits.stream().filter(d -> !sauf.contains(d)).map(d -> d.getLibelle()).collect(Collectors.joining(" ; "));
        return liste.isEmpty() ? "" : debut + liste;
    }

    private static String decrire(Utilisateur u, DroitTemporaire t) {
        return u.getLogin() + " : " + t.getDroit().getLibelle() + ", jusqu'au " + t.getJusquAu().format(ControlePlanning.DATE) + " (" + t.getMotif() + ")";
    }
}
