package com.gestionscolaire.controller;

import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import com.gestionscolaire.acces.RoleCree;
import com.gestionscolaire.acces.RolesCrees;
import com.gestionscolaire.dto.ChangePasswordDto;
import com.gestionscolaire.dto.UtilisateurCreateDto;
import com.gestionscolaire.dto.UtilisateurDto;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.UtilisateurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/utilisateurs")
@RequiredArgsConstructor
public class UtilisateurController {

    private final UtilisateurService utilisateurService;
    private final PasswordEncoder passwordEncoder;
    private final JournalAuditService journalAuditService;
    private final ObjectProvider<ExtensionSecurite> extensionSecurite;
    private final RolesCrees rolesCrees;

    @GetMapping
    public Page<UtilisateurDto> findAll(@RequestParam(required = false) Role role,
                                         @PageableDefault(size = 20) Pageable pageable) {
        Page<Utilisateur> page = role != null
                ? utilisateurService.findByRole(role, pageable)
                : utilisateurService.findAll(pageable);
        Map<UUID, RoleCree> crees = rolesCrees.parCompte();
        return page.map(u -> toDto(u, crees));
    }

    /** Rôles créés par la direction, à proposer avec les autres dans la fiche d'un compte. */
    @GetMapping("/roles-crees")
    public List<RoleCree> rolesCrees() {
        return rolesCrees.roles();
    }

    @GetMapping("/{id}")
    public UtilisateurDto findById(@PathVariable UUID id) {
        return toDto(utilisateurService.findById(id));
    }

    @GetMapping("/login/{login}")
    public UtilisateurDto findByLogin(@PathVariable String login) {
        return toDto(utilisateurService.findByLogin(login));
    }

    /** Corbeille : comptes soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    @GetMapping("/supprimes")
    public List<UtilisateurDto> supprimes() {
        return utilisateurService.findSupprimes().stream().map(this::toDto).toList();
    }

    /**
     * Crée un compte : le mot de passe est généré par le serveur et envoyé par e-mail au
     * titulaire, qui devra en choisir un nouveau dès sa première connexion - jamais saisi ici.
     */
    @PostMapping
    public ResponseEntity<UtilisateurDto> create(@Valid @RequestBody UtilisateurCreateDto dto) {
        Utilisateur utilisateur = Utilisateur.builder()
                .nom(dto.nom())
                .prenom(dto.prenom())
                .login(dto.login())
                .email(dto.email())
                .telephone(dto.telephone())
                .role(dto.role())
                .finAcces(dto.finAcces())
                .build();
        Utilisateur cree = rolesCrees.creer(utilisateur, dto.roleCreeId());
        journalAuditService.tracer(utilisateurConnecte(), "CREATION", "Utilisateur", cree.getId(),
                null, decrire(cree));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    /**
     * Met à jour le profil (nom, prénom, email, téléphone, rôle) sans jamais toucher
     * au mot de passe ni au login - passez par /mot-de-passe pour changer le mot de passe.
     */
    @PutMapping("/{id}")
    public UtilisateurDto update(@PathVariable UUID id, @Valid @RequestBody UtilisateurDto dto) {
        Utilisateur existant = utilisateurService.findById(id);
        String ancienneValeur = decrire(existant);
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        if (extension != null && (existant.getRole() != dto.role() || dto.finAcces() != null && !dto.finAcces().equals(existant.getFinAcces()))) {
            extension.avantPerteDAcces(existant);
        }
        existant.setNom(dto.nom());
        existant.setPrenom(dto.prenom());
        existant.setEmail(dto.email());
        existant.setTelephone(dto.telephone());
        existant.setRole(dto.role());
        if (!Objects.equals(existant.getFinAcces(), dto.finAcces())) {
            utilisateurService.verifierFinAcces(dto.finAcces());
            existant.setFinAcces(dto.finAcces());
        }
        Utilisateur miseAJour = rolesCrees.modifier(id, existant, dto.roleCreeId());
        journalAuditService.tracer(utilisateurConnecte(), "MODIFICATION", "Utilisateur", id,
                ancienneValeur, decrire(miseAJour) + (miseAJour.getFinAcces() == null ? "" : ", accès jusqu'au " + miseAJour.getFinAcces()));
        return toDto(miseAJour);
    }

    /** Change le mot de passe d'un compte ; le nouveau mot de passe est haché avant sauvegarde. */
    @PostMapping("/{id}/mot-de-passe")
    public ResponseEntity<Void> changerMotDePasse(@PathVariable UUID id, @Valid @RequestBody ChangePasswordDto dto) {
        Utilisateur existant = utilisateurService.findById(id);
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        if (extension != null) {
            extension.verifierMotDePasse(existant, dto.nouveauMotDePasse());
        }
        existant.setMotDePasseHash(passwordEncoder.encode(dto.nouveauMotDePasse()));
        utilisateurService.update(id, existant);
        return ResponseEntity.noContent().build();
    }

    /** Nouveau lien par e-mail, ou nouveau code par SMS : la direction ne voit jamais le mot de passe. */
    @PostMapping("/{id}/identifiants")
    public UtilisateurDto renvoyerIdentifiants(@PathVariable UUID id) {
        Utilisateur utilisateur = utilisateurService.renvoyerIdentifiants(id);
        journalAuditService.tracer(utilisateurConnecte(), "RENVOI_IDENTIFIANTS", "Utilisateur", id, null, utilisateur.getLogin());
        return toDto(utilisateur);
    }

    @PostMapping("/{id}/activer")
    public ResponseEntity<Void> activer(@PathVariable UUID id) {
        utilisateurService.activerCompte(id);
        journalAuditService.tracer(utilisateurConnecte(), "ACTIVATION_COMPTE", "Utilisateur", id, null, null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/desactiver")
    public ResponseEntity<Void> desactiver(@PathVariable UUID id) {
        utilisateurService.desactiverCompte(id);
        journalAuditService.tracer(utilisateurConnecte(), "DESACTIVATION_COMPTE", "Utilisateur", id, null, null);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        Utilisateur existant = utilisateurService.findById(id);
        utilisateurService.deleteById(id);
        journalAuditService.tracer(utilisateurConnecte(), "SUPPRESSION", "Utilisateur", id,
                existant.getLogin() + " (" + existant.getRole() + ")", null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restaurer")
    public UtilisateurDto restaurer(@PathVariable UUID id) {
        Utilisateur restaure = utilisateurService.restaurer(id);
        journalAuditService.tracer(utilisateurConnecte(), "RESTAURATION", "Utilisateur", id,
                null, restaure.getLogin() + " (" + restaure.getRole() + ")");
        return toDto(restaure);
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurService.findByLogin(authentication.getName());
    }

    private String decrire(Utilisateur u) {
        RoleCree cree = rolesCrees.parCompte().get(u.getId());
        return u.getLogin() + " (" + (cree == null ? u.getRole() : cree.nom()) + ")";
    }

    private UtilisateurDto toDto(Utilisateur u) {
        return toDto(u, rolesCrees.parCompte());
    }

    private static UtilisateurDto toDto(Utilisateur u, Map<UUID, RoleCree> crees) {
        RoleCree cree = crees.get(u.getId());
        return new UtilisateurDto(u.getId(), u.getNom(), u.getPrenom(), u.getLogin(),
                u.getEmail(), u.getTelephone(), u.getPhoto(), u.getRole(), u.getStatutActif(),
                u.getDateCreation(), u.getDerniereConnexion(), u.isMotDePasseAChanger(), u.getFinAcces(), u.getCodeProvisoireExpireLe(),
                cree == null ? null : cree.id(), cree == null ? null : cree.nom());
    }
}
