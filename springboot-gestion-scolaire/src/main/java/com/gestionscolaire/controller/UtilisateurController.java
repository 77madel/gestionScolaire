package com.gestionscolaire.controller;

import com.gestionscolaire.dto.ChangePasswordDto;
import com.gestionscolaire.dto.UtilisateurCreateDto;
import com.gestionscolaire.dto.UtilisateurDto;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.service.UtilisateurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/utilisateurs")
@RequiredArgsConstructor
public class UtilisateurController {

    private final UtilisateurService utilisateurService;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    public Page<UtilisateurDto> findAll(@RequestParam(required = false) Role role,
                                         @PageableDefault(size = 20) Pageable pageable) {
        Page<Utilisateur> page = role != null
                ? utilisateurService.findByRole(role, pageable)
                : utilisateurService.findAll(pageable);
        return page.map(this::toDto);
    }

    @GetMapping("/{id}")
    public UtilisateurDto findById(@PathVariable UUID id) {
        return toDto(utilisateurService.findById(id));
    }

    @GetMapping("/login/{login}")
    public UtilisateurDto findByLogin(@PathVariable String login) {
        return toDto(utilisateurService.findByLogin(login));
    }

    /** Crée un compte : le mot de passe en clair n'est jamais persisté tel quel, il est haché ici. */
    @PostMapping
    public ResponseEntity<UtilisateurDto> create(@Valid @RequestBody UtilisateurCreateDto dto) {
        Utilisateur utilisateur = Utilisateur.builder()
                .nom(dto.nom())
                .prenom(dto.prenom())
                .login(dto.login())
                .motDePasseHash(passwordEncoder.encode(dto.motDePasse()))
                .email(dto.email())
                .telephone(dto.telephone())
                .role(dto.role())
                .statutActif(Boolean.TRUE)
                .dateCreation(LocalDateTime.now())
                .build();
        Utilisateur cree = utilisateurService.create(utilisateur);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    /**
     * Met à jour le profil (nom, prénom, email, téléphone, rôle) sans jamais toucher
     * au mot de passe ni au login - passez par /mot-de-passe pour changer le mot de passe.
     */
    @PutMapping("/{id}")
    public UtilisateurDto update(@PathVariable UUID id, @Valid @RequestBody UtilisateurDto dto) {
        Utilisateur existant = utilisateurService.findById(id);
        existant.setNom(dto.nom());
        existant.setPrenom(dto.prenom());
        existant.setEmail(dto.email());
        existant.setTelephone(dto.telephone());
        existant.setRole(dto.role());
        return toDto(utilisateurService.update(id, existant));
    }

    /** Change le mot de passe d'un compte ; le nouveau mot de passe est haché avant sauvegarde. */
    @PostMapping("/{id}/mot-de-passe")
    public ResponseEntity<Void> changerMotDePasse(@PathVariable UUID id, @Valid @RequestBody ChangePasswordDto dto) {
        Utilisateur existant = utilisateurService.findById(id);
        existant.setMotDePasseHash(passwordEncoder.encode(dto.nouveauMotDePasse()));
        utilisateurService.update(id, existant);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/activer")
    public ResponseEntity<Void> activer(@PathVariable UUID id) {
        utilisateurService.activerCompte(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/desactiver")
    public ResponseEntity<Void> desactiver(@PathVariable UUID id) {
        utilisateurService.desactiverCompte(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        utilisateurService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private UtilisateurDto toDto(Utilisateur u) {
        return new UtilisateurDto(u.getId(), u.getNom(), u.getPrenom(), u.getLogin(),
                u.getEmail(), u.getTelephone(), u.getRole(), u.getStatutActif(),
                u.getDateCreation(), u.getDerniereConnexion());
    }
}
