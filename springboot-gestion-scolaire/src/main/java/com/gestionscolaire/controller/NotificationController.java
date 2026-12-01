package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.AnnonceDto;
import com.gestionscolaire.dto.AnnonceRequeteDto;
import com.gestionscolaire.dto.NotificationDto;
import com.gestionscolaire.model.Annonce;
import com.gestionscolaire.model.Notification;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final UtilisateurRepository utilisateurRepository;

    @GetMapping("/{id}")
    public NotificationDto findById(@PathVariable UUID id) {
        return toDto(notificationService.findById(id));
    }

    @GetMapping("/destinataire/{destinataireId}")
    public Page<NotificationDto> findByDestinataire(@PathVariable UUID destinataireId,
                                                      @PageableDefault(size = 20) Pageable pageable) {
        return notificationService.findByDestinataire(destinataireId, pageable).map(this::toDto);
    }

    @PostMapping
    public ResponseEntity<NotificationDto> envoyer(@RequestParam UUID destinataireId, @RequestBody NotificationDto dto) {
        Utilisateur destinataire = utilisateurRepository.findById(destinataireId)
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable : " + destinataireId));
        Notification envoyee = notificationService.envoyer(destinataire, dto.type(), dto.canal(), dto.contenu());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(envoyee));
    }

    /**
     * Diffuse une annonce de la direction aux tuteurs ayant un compte des élèves d'une classe,
     * d'un niveau, ou de tout l'établissement (aucun classeId/niveauId renseigné) - cf. COM-02.
     * Réservée à l'administration/au secrétariat/à la responsabilité pédagogique.
     */
    @PostMapping("/annonce")
    public AnnonceDto envoyerAnnonce(@RequestBody AnnonceRequeteDto dto) {
        Utilisateur expediteur = utilisateurConnecte();
        Annonce annonce = notificationService.envoyerAnnonce(expediteur != null ? expediteur.getId() : null,
                dto.classeId(), dto.niveauId(), dto.anneeScolaireId(), dto.message());
        return toDto(annonce);
    }

    /** Historique des annonces diffusées, les plus récentes d'abord - cf. COM-02. */
    @GetMapping("/annonce")
    public Page<AnnonceDto> findAnnonces(@PageableDefault(size = 20) Pageable pageable) {
        return notificationService.findAnnonces(pageable).map(this::toDto);
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getDestinataire().getId(), n.getType(), n.getCanal(),
                n.getContenu(), n.getDateEnvoi(), n.getStatutRemise());
    }

    private AnnonceDto toDto(Annonce a) {
        return new AnnonceDto(a.getId(), a.getExpediteur() != null ? a.getExpediteur().getId() : null,
                a.getExpediteur() != null ? a.getExpediteur().getPrenom() + " " + a.getExpediteur().getNom() : null,
                a.getPortee(), a.getClasse() != null ? a.getClasse().getId() : null,
                a.getNiveau() != null ? a.getNiveau().getId() : null, a.getMessage(), a.getDateEnvoi(),
                a.getNombreDestinataires());
    }
}
