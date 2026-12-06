package com.gestionscolaire.service;

import com.gestionscolaire.model.DemandeTransfertEleve;
import com.gestionscolaire.model.NotificationInterne;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutDemandeTransfert;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NotificationInterneRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.impl.NotificationInterneServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Vérifie que les deux parties d'un transfert sont bien notifiées (fil d'actualité in-app) :
 * la destination à la proposition, l'origine à la réponse - cf. demande utilisateur
 * "si transfert est demandé établissement doit être notifié".
 */
@ExtendWith(MockitoExtension.class)
class NotificationInterneTransfertTest {

    @Mock private NotificationInterneRepository notificationInterneRepository;
    @Mock private TuteurRepository tuteurRepository;
    @Mock private InscriptionRepository inscriptionRepository;
    @Mock private UtilisateurRepository utilisateurRepository;

    @InjectMocks
    private NotificationInterneServiceImpl notificationInterneService;

    private DemandeTransfertEleve demande(UUID origineId, UUID destinationId, StatutDemandeTransfert statut) {
        return DemandeTransfertEleve.builder()
                .id(UUID.randomUUID())
                .etablissementOrigineId(origineId)
                .etablissementDestinationId(destinationId)
                .nom("Diallo").prenom("Awa")
                .motif("Déménagement")
                .statut(statut)
                .dateProposition(LocalDateTime.now())
                .build();
    }

    @Test
    void notifierPropositionTransfert_devraitNotifierChaqueAdministrateurDeLaDestination() {
        UUID origineId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        Utilisateur admin1 = Utilisateur.builder().id(UUID.randomUUID()).build();
        Utilisateur admin2 = Utilisateur.builder().id(UUID.randomUUID()).build();
        when(utilisateurRepository.findByRoleAndEtablissementId(Role.ADMINISTRATEUR, destinationId))
                .thenReturn(List.of(admin1, admin2));

        notificationInterneService.notifierPropositionTransfert(demande(origineId, destinationId, StatutDemandeTransfert.EN_ATTENTE));

        ArgumentCaptor<NotificationInterne> captor = ArgumentCaptor.forClass(NotificationInterne.class);
        verify(notificationInterneRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        List<NotificationInterne> enregistrees = captor.getAllValues();
        assertThat(enregistrees).extracting(NotificationInterne::getDestinataire).containsExactlyInAnyOrder(admin1, admin2);
        assertThat(enregistrees).allSatisfy(n -> {
            assertThat(n.getEtablissementId()).isEqualTo(destinationId);
            assertThat(n.getType()).isEqualTo(TypeNotificationInterne.INFO);
            assertThat(n.getMessage()).contains("Awa Diallo");
        });
    }

    @Test
    void notifierReponseTransfert_accepteeDevraitNotifierLOrigine() {
        UUID origineId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        Utilisateur adminOrigine = Utilisateur.builder().id(UUID.randomUUID()).build();
        when(utilisateurRepository.findByRoleAndEtablissementId(Role.ADMINISTRATEUR, origineId))
                .thenReturn(List.of(adminOrigine));

        notificationInterneService.notifierReponseTransfert(demande(origineId, destinationId, StatutDemandeTransfert.ACCEPTEE));

        ArgumentCaptor<NotificationInterne> captor = ArgumentCaptor.forClass(NotificationInterne.class);
        verify(notificationInterneRepository).save(captor.capture());
        assertThat(captor.getValue().getEtablissementId()).isEqualTo(origineId);
        assertThat(captor.getValue().getTitre()).isEqualTo("Transfert accepté");
    }

    @Test
    void notifierReponseTransfert_refuseeDevraitInclureLeCommentaire() {
        UUID origineId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        Utilisateur adminOrigine = Utilisateur.builder().id(UUID.randomUUID()).build();
        when(utilisateurRepository.findByRoleAndEtablissementId(Role.ADMINISTRATEUR, origineId))
                .thenReturn(List.of(adminOrigine));
        DemandeTransfertEleve demandeRefusee = demande(origineId, destinationId, StatutDemandeTransfert.REFUSEE);
        demandeRefusee.setCommentaireReponse("Effectif complet");

        notificationInterneService.notifierReponseTransfert(demandeRefusee);

        ArgumentCaptor<NotificationInterne> captor = ArgumentCaptor.forClass(NotificationInterne.class);
        verify(notificationInterneRepository).save(captor.capture());
        assertThat(captor.getValue().getTitre()).isEqualTo("Transfert refusé");
        assertThat(captor.getValue().getMessage()).contains("Effectif complet");
    }
}
