package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Annonce;
import com.gestionscolaire.model.Notification;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.CanalNotification;
import com.gestionscolaire.model.enums.TypeNotification;

import java.util.List;
import java.util.UUID;

public interface NotificationService {

    /**
     * Envoie (ou met en file d'attente) une notification à un utilisateur.
     * L'envoi effectif SMS/e-mail est délégué à une passerelle externe (hors périmètre
     * de cette couche service) ; ici on trace la notification et son statut de remise.
     */
    Notification envoyer(Utilisateur destinataire, TypeNotification type, CanalNotification canal, String contenu);

    /**
     * Notifie (e-mail et/ou SMS) chaque tuteur de l'élève ayant un compte - cf. ABS-06/COM-01.
     * Les tuteurs sans compte de connexion ne sont pas notifiables par ce mécanisme.
     */
    List<Notification> notifierTuteursEleve(UUID eleveId, TypeNotification type, String contenu);

    /**
     * Diffuse une annonce de la direction aux tuteurs ayant un compte des élèves d'une classe,
     * d'un niveau, ou de tout l'établissement - cf. COM-01/COM-02. classeId et niveauId ne
     * peuvent jamais être renseignés ensemble ; si aucun des deux ne l'est, la diffusion cible
     * tout l'établissement (anneeScolaireId requis pour résoudre les classes niveau/établissement).
     * Un même tuteur rattaché à plusieurs élèves concernés n'est notifié qu'une fois ; la
     * diffusion elle-même est tracée dans Annonce pour historique.
     */
    Annonce envoyerAnnonce(UUID expediteurId, UUID classeId, UUID niveauId, UUID anneeScolaireId, String message);

    /** Historique des annonces diffusées, les plus récentes d'abord - cf. COM-02. */
    Page<Annonce> findAnnonces(Pageable pageable);

    List<Notification> findByDestinataire(UUID destinataireId);
    Page<Notification> findByDestinataire(UUID destinataireId, Pageable pageable);

    Notification findById(UUID id);
}
