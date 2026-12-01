package com.gestionscolaire.controller;

import com.gestionscolaire.dto.NotificationInterneDto;
import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Fil d'actualité de l'espace élève/parent ("Journal") : toujours scopé à l'utilisateur
 * authentifié (un élève voit les siennes, un parent voit celles de tous ses enfants, puisque
 * chacun reçoit ses propres lignes de notification lors de la création).
 */
@RestController
@RequestMapping("/api/espace-eleve/notifications")
@RequiredArgsConstructor
public class EspaceEleveNotificationController {

    private final NotificationInterneService notificationInterneService;
    private final UtilisateurRepository utilisateurRepository;

    @GetMapping
    public Page<NotificationInterneDto> findMesNotifications(@RequestParam(required = false) TypeNotificationInterne type,
                                                                @RequestParam(required = false, defaultValue = "false") boolean nonLues,
                                                                @PageableDefault(size = 20) Pageable pageable) {
        Utilisateur utilisateur = utilisateurConnecte();
        return notificationInterneService.findMesNotifications(utilisateur.getId(), type, nonLues, pageable).map(this::toDto);
    }

    @GetMapping("/non-lues/count")
    public long compterNonLues() {
        return notificationInterneService.compterNonLues(utilisateurConnecte().getId());
    }

    @PostMapping("/{id}/lue")
    public NotificationInterneDto marquerLue(@PathVariable UUID id) {
        Utilisateur utilisateur = utilisateurConnecte();
        return toDto(notificationInterneService.marquerLue(id, utilisateur.getId()));
    }

    @PostMapping("/tout-lire")
    public void marquerToutLu() {
        notificationInterneService.marquerToutLu(utilisateurConnecte().getId());
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new com.gestionscolaire.exception.ResourceNotFoundException("Utilisateur introuvable."));
    }

    private NotificationInterneDto toDto(NotificationInterne n) {
        return new NotificationInterneDto(n.getId(), n.getType(), n.getTitre(), n.getMessage(), n.getLienCible(),
                n.getReferenceId(), n.isLue(), n.getDateCreation());
    }
}
