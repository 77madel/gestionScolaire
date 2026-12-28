package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.NotificationInterneRepository;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Prévient, dans l'application, les étudiants et les enseignants qui ont un compte (EF-EDT-08). */
@Component
@RequiredArgsConstructor
class AlertePlanning {

    private static final String LIEN_ETUDIANT = "/espace-eleve/emploi-du-temps";
    private static final String LIEN_ENSEIGNANT = "/espace-enseignant/emploi-du-temps";

    private final GroupeMembreRepository membreRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final NotificationInterneRepository notificationRepository;
    private final Messagerie messagerie;

    void prevenir(Collection<UUID> groupeIds, Collection<UUID> enseignantIds, String titre, String message) {
        List<UUID> inscriptions = membreRepository.findByGroupeIdIn(groupeIds).stream().map(GroupeMembre::getInscriptionId).distinct().toList();
        List<UUID> eleves = inscriptionRepository.findAllById(inscriptions).stream().map(InscriptionUniversitaire::getEleveId).distinct().toList();
        LocalDateTime maintenant = LocalDateTime.now();
        messagerie.etudiants(eleveRepository.findAllById(eleves), new Messagerie.Avis(TypeMessage.EMPLOI_DU_TEMPS, TypeNotificationInterne.INFO, titre, message, LIEN_ETUDIANT));
        enseignantRepository.findAllById(enseignantIds).stream().map(Enseignant::getUtilisateur).filter(Objects::nonNull)
                .forEach(u -> creer(u, titre, message, LIEN_ENSEIGNANT, maintenant));
    }

    private void creer(Utilisateur destinataire, String titre, String message, String lien, LocalDateTime date) {
        notificationRepository.save(NotificationInterne.builder().destinataire(destinataire).type(TypeNotificationInterne.INFO)
                .titre(titre).message(message).lienCible(lien).dateCreation(date).build());
    }
}
