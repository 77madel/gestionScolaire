package com.gestionscolaire.service.impl;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.model.Annonce;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.Notification;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.CanalNotification;
import com.gestionscolaire.model.enums.PorteeAnnonce;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutRemise;
import com.gestionscolaire.model.enums.TypeNotification;
import com.gestionscolaire.repository.AnnonceRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.NotificationRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Trace chaque notification en base ET déclenche réellement son envoi via la
 * passerelle correspondant au canal (SMTP pour e-mail, HTTP générique pour SMS).
 * Le statut de remise (ENVOYE/ECHEC) reflète le résultat réel de l'envoi.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final EmailGateway emailGateway;
    private final SmsGateway smsGateway;
    private final TuteurRepository tuteurRepository;
    private final ClasseRepository classeRepository;
    private final NiveauRepository niveauRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AnnonceRepository annonceRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final SecurityService securityService;

    @Override
    public Notification envoyer(Utilisateur destinataire, TypeNotification type, CanalNotification canal, String contenu) {
        return envoyer(destinataire, type, canal, contenu, null);
    }

    private Notification envoyer(Utilisateur destinataire, TypeNotification type, CanalNotification canal,
                                  String contenu, Annonce annonce) {
        Notification notification = Notification.builder()
                .destinataire(destinataire)
                .type(type)
                .canal(canal)
                .contenu(contenu)
                .dateEnvoi(LocalDateTime.now())
                .statutRemise(StatutRemise.EN_ATTENTE)
                .annonce(annonce)
                .build();
        notification = notificationRepository.save(notification);

        boolean succes = switch (canal) {
            case EMAIL -> emailGateway.envoyer(destinataire.getEmail(), libelleType(type), contenu);
            case SMS -> smsGateway.envoyer(destinataire.getTelephone(), contenu);
        };

        notification.setStatutRemise(succes ? StatutRemise.ENVOYE : StatutRemise.ECHEC);
        return notificationRepository.save(notification);
    }

    @Override
    public List<Notification> notifierTuteursEleve(UUID eleveId, TypeNotification type, String contenu) {
        List<Notification> envoyees = new ArrayList<>();
        for (Tuteur tuteur : type == TypeNotification.BULLETIN_PUBLIE ? tuteurRepository.findPourBulletins(eleveId) : tuteurRepository.findByEleveId(eleveId)) {
            Utilisateur destinataire = tuteur.getUtilisateur();
            if (destinataire == null) {
                continue;
            }
            envoyees.addAll(envoyerSurTousLesCanauxDisponibles(destinataire, type, contenu, null));
        }
        return envoyees;
    }

    /**
     * classeId seul -> CLASSE ; niveauId seul -> NIVEAU ; aucun des deux -> ETABLISSEMENT (toutes
     * les classes de l'année scolaire) - cf. COM-02. Les deux ne peuvent jamais être renseignés
     * ensemble. niveauId et ETABLISSEMENT nécessitent anneeScolaireId pour résoudre les classes.
     */
    @Override
    public Annonce envoyerAnnonce(UUID expediteurId, UUID classeId, UUID niveauId, UUID anneeScolaireId, String message) {
        if (classeId != null && niveauId != null) {
            throw new RegleGestionException("Une annonce ne peut pas cibler à la fois une classe et un niveau.");
        }

        PorteeAnnonce portee;
        Classe classeCible = null;
        Niveau niveauCible = null;
        List<Classe> classes;

        if (classeId != null) {
            portee = PorteeAnnonce.CLASSE;
            classeCible = classeRepository.findById(classeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
            classes = List.of(classeCible);
        } else if (niveauId != null) {
            portee = PorteeAnnonce.NIVEAU;
            niveauCible = niveauRepository.findById(niveauId)
                    .orElseThrow(() -> new ResourceNotFoundException("Niveau", niveauId));
            classes = classeRepository.findByNiveauIdAndAnneeScolaireId(niveauId, anneeScolaireId);
        } else {
            portee = PorteeAnnonce.ETABLISSEMENT;
            classes = classeRepository.findByAnneeScolaireIdAndEtablissementId(anneeScolaireId, TenantContext.get());
        }

        Set<UUID> elevesIds = classes.stream()
                .flatMap(classe -> inscriptionRepository.findAdmis(classe.getId()).stream())
                .map(inscription -> inscription.getEleve().getId())
                .collect(Collectors.toSet());

        // Un même tuteur peut être rattaché à plusieurs élèves concernés (fratrie dans la même
        // classe/niveau/établissement) : on déduplique par utilisateur avant l'envoi pour ne pas
        // le notifier plusieurs fois de la même annonce.
        Map<UUID, Utilisateur> destinatairesDistincts = new LinkedHashMap<>();
        for (UUID eleveId : elevesIds) {
            for (Tuteur tuteur : tuteurRepository.findByEleveId(eleveId)) {
                if (tuteur.getUtilisateur() != null) {
                    destinatairesDistincts.putIfAbsent(tuteur.getUtilisateur().getId(), tuteur.getUtilisateur());
                }
            }
        }

        Utilisateur expediteur = expediteurId != null ? utilisateurRepository.findById(expediteurId).orElse(null) : null;
        Annonce annonce = annonceRepository.save(Annonce.builder()
                .expediteur(expediteur)
                .portee(portee)
                .classe(classeCible)
                .niveau(niveauCible)
                .message(message)
                .dateEnvoi(LocalDateTime.now())
                .nombreDestinataires(destinatairesDistincts.size())
                .build());

        for (Utilisateur destinataire : destinatairesDistincts.values()) {
            envoyerSurTousLesCanauxDisponibles(destinataire, TypeNotification.ANNONCE_GENERALE, message, annonce);
        }
        return annonce;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Annonce> findAnnonces(Pageable pageable) {
        return annonceRepository.findByEtablissementIdOrderByDateEnvoiDesc(TenantContext.get(), pageable);
    }

    private List<Notification> envoyerSurTousLesCanauxDisponibles(Utilisateur destinataire, TypeNotification type,
                                                                     String contenu, Annonce annonce) {
        List<Notification> envoyees = new ArrayList<>();
        if (destinataire.getEmail() != null && !destinataire.getEmail().isBlank()) {
            envoyees.add(envoyer(destinataire, type, CanalNotification.EMAIL, contenu, annonce));
        }
        if (destinataire.getTelephone() != null && !destinataire.getTelephone().isBlank()) {
            envoyees.add(envoyer(destinataire, type, CanalNotification.SMS, contenu, annonce));
        }
        return envoyees;
    }

    private String libelleType(TypeNotification type) {
        return switch (type) {
            case ABSENCE -> "Absence signalée";
            case RETARD -> "Retard signalé";
            case BULLETIN_PUBLIE -> "Bulletin scolaire disponible";
            case ANNONCE_GENERALE -> "Information de l'établissement";
            case MODIFICATION_EDT -> "Modification de l'emploi du temps";
        };
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> findByDestinataire(UUID destinataireId) {
        return notificationRepository.findByDestinataireIdOrderByDateEnvoiDesc(destinataireId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Notification> findByDestinataire(UUID destinataireId, Pageable pageable) {
        return notificationRepository.findByDestinataireId(destinataireId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Notification findById(UUID id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", id));
        securityService.verifierMemeEtablissement(notification.getEtablissementId());
        return notification;
    }
}
