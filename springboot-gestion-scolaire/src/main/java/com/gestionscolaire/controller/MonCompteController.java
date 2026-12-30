package com.gestionscolaire.controller;

import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import com.gestionscolaire.dto.ChangerMonMotDePasseDto;
import com.gestionscolaire.dto.ProfilUpdateDto;
import com.gestionscolaire.dto.UtilisateurDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Set;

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

    private static final Set<String> TYPES_IMAGE_AUTORISES = Set.of("image/jpeg", "image/png");
    private static final long TAILLE_MAX_PHOTO = 3 * 1024 * 1024; // 3 Mo

    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurService utilisateurService;
    private final PasswordEncoder passwordEncoder;
    private final StorageService storageService;
    private final ObjectProvider<ExtensionSecurite> extensionSecurite;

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

    /** Photo de profil de l'utilisateur connecté - cf. signalement "doit pouvoir modifier la photo de son profil". */
    @PostMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UtilisateurDto uploaderPhoto(@RequestParam("fichier") MultipartFile fichier) {
        Utilisateur utilisateur = utilisateurConnecte();

        if (fichier == null || fichier.isEmpty()) {
            throw new RegleGestionException("Aucun fichier reçu.");
        }
        if (fichier.getSize() > TAILLE_MAX_PHOTO) {
            throw new RegleGestionException("La photo dépasse la taille maximale autorisée (3 Mo).");
        }
        String typeContenu = fichier.getContentType();
        if (typeContenu == null || !TYPES_IMAGE_AUTORISES.contains(typeContenu.toLowerCase())) {
            throw new RegleGestionException("Format de photo non supporté (JPEG ou PNG uniquement).");
        }
        com.gestionscolaire.fichier.SignatureFichier.verifier(fichier, typeContenu);

        String extension = "image/png".equals(typeContenu.toLowerCase()) ? ".png" : ".jpg";
        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de lire la photo envoyée", e);
        }

        String chemin = storageService.sauvegarder("photos", utilisateur.getId() + extension, contenu);
        utilisateur.setPhoto(chemin);
        return toDto(utilisateurService.update(utilisateur.getId(), utilisateur));
    }

    @GetMapping("/photo")
    public ResponseEntity<byte[]> telechargerPhoto() {
        Utilisateur utilisateur = utilisateurConnecte();
        if (utilisateur.getPhoto() == null || utilisateur.getPhoto().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(utilisateur.getPhoto());
        MediaType type = utilisateur.getPhoto().toLowerCase().endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(contenu);
    }

    @PostMapping("/mot-de-passe")
    public ResponseEntity<Void> changerMotDePasse(@Valid @RequestBody ChangerMonMotDePasseDto dto) {
        Utilisateur utilisateur = utilisateurConnecte();
        if (!passwordEncoder.matches(dto.ancienMotDePasse(), utilisateur.getMotDePasseHash())) {
            throw new RegleGestionException("Le mot de passe actuel est incorrect.");
        }
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        if (extension != null) {
            extension.verifierMotDePasse(utilisateur, dto.nouveauMotDePasse());
        }
        utilisateur.setMotDePasseHash(passwordEncoder.encode(dto.nouveauMotDePasse()));
        utilisateur.setMotDePasseAChanger(false);
        utilisateur.setCodeProvisoireExpireLe(null);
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
                u.getEmail(), u.getTelephone(), u.getPhoto(), u.getRole(), u.getStatutActif(),
                u.getDateCreation(), u.getDerniereConnexion(), u.isMotDePasseAChanger(), u.getFinAcces(), u.getCodeProvisoireExpireLe(), null, null);
    }
}
