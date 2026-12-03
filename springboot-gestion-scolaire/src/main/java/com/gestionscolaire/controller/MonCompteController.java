package com.gestionscolaire.controller;

import com.gestionscolaire.dto.ChangerMonMotDePasseDto;
import com.gestionscolaire.dto.ProfilUpdateDto;
import com.gestionscolaire.dto.UtilisateurDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.UtilisateurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

/**
 * Profil de l'utilisateur actuellement connecté (tous rôles) : consultation, mise à jour des
 * coordonnées, changement de mot de passe. Toujours résolu via le jeton d'authentification,
 * jamais via un id transmis par le client - cf. EspaceEleveNotificationController pour le
 * même principe.
 */
@RestController
@RequestMapping("/api/mon-compte")
@RequiredArgsConstructor
public class MonCompteController {

    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurService utilisateurService;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    public UtilisateurDto consulter() {
        return toDto(utilisateurConnecte());
    }

    @PutMapping
    public UtilisateurDto modifier(@Valid @RequestBody ProfilUpdateDto dto) {
        Utilisateur utilisateur = utilisateurConnecte();
        utilisateur.setNom(dto.nom());
        utilisateur.setPrenom(dto.prenom());
        utilisateur.setEmail(dto.email());
        utilisateur.setTelephone(dto.telephone());
        return toDto(utilisateurService.update(utilisateur.getId(), utilisateur));
    }

    @PostMapping("/mot-de-passe")
    public ResponseEntity<Void> changerMotDePasse(@Valid @RequestBody ChangerMonMotDePasseDto dto) {
        Utilisateur utilisateur = utilisateurConnecte();
        if (!passwordEncoder.matches(dto.ancienMotDePasse(), utilisateur.getMotDePasseHash())) {
            throw new RegleGestionException("Le mot de passe actuel est incorrect.");
        }
        utilisateur.setMotDePasseHash(passwordEncoder.encode(dto.nouveauMotDePasse()));
        utilisateur.setMotDePasseAChanger(false);
        utilisateurService.update(utilisateur.getId(), utilisateur);
        return ResponseEntity.noContent().build();
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable."));
    }

    private UtilisateurDto toDto(Utilisateur u) {
        return new UtilisateurDto(u.getId(), u.getNom(), u.getPrenom(), u.getLogin(),
                u.getEmail(), u.getTelephone(), u.getRole(), u.getStatutActif(),
                u.getDateCreation(), u.getDerniereConnexion(), u.isMotDePasseAChanger());
    }
}
