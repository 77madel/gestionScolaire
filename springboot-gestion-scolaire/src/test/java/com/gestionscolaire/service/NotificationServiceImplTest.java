package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.gateway.EmailGateway;
import com.gestionscolaire.gateway.SmsGateway;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.PorteeAnnonce;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.TypeNotification;
import com.gestionscolaire.repository.AnnonceRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.NotificationRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Vérifie la notification automatique des tuteurs (cf. ABS-06/COM-01) et la diffusion d'une
 * annonce de la direction à une classe, un niveau, ou tout l'établissement, sans doublon pour
 * les tuteurs de plusieurs enfants concernés (cf. COM-02).
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private EmailGateway emailGateway;

    @Mock
    private SmsGateway smsGateway;

    @Mock
    private TuteurRepository tuteurRepository;

    @Mock
    private ClasseRepository classeRepository;

    @Mock
    private NiveauRepository niveauRepository;

    @Mock
    private InscriptionRepository inscriptionRepository;

    @Mock
    private AnnonceRepository annonceRepository;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    private Utilisateur utilisateurAvecContact(String email, String telephone) {
        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setId(UUID.randomUUID());
        utilisateur.setEmail(email);
        utilisateur.setTelephone(telephone);
        return utilisateur;
    }

    @Test
    void notifierTuteursEleve_devraitEnvoyerSurChaqueCanalDisponible_pourChaqueTuteurAvecCompte() {
        UUID eleveId = UUID.randomUUID();
        Utilisateur avecEmailEtTelephone = utilisateurAvecContact("parent1@test.fr", "0600000001");
        Tuteur tuteurAvecCompte = Tuteur.builder().id(UUID.randomUUID()).utilisateur(avecEmailEtTelephone).build();
        Tuteur tuteurSansCompte = Tuteur.builder().id(UUID.randomUUID()).utilisateur(null).build();

        when(tuteurRepository.findByEleveId(eleveId)).thenReturn(List.of(tuteurAvecCompte, tuteurSansCompte));
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);
        when(smsGateway.envoyer(any(), any())).thenReturn(true);

        List<Notification> envoyees = notificationService.notifierTuteursEleve(eleveId, TypeNotification.BULLETIN_PUBLIE, "Le bulletin est disponible.");

        assertThat(envoyees).hasSize(2);
        verify(emailGateway).envoyer(eq("parent1@test.fr"), any(), any());
        verify(smsGateway).envoyer(eq("0600000001"), any());
    }

    @Test
    void envoyerAnnonce_devraitEchouer_siClasseEtNiveauRenseignesEnsemble() {
        assertThatThrownBy(() -> notificationService.envoyerAnnonce(null, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Info"))
                .isInstanceOf(RegleGestionException.class);
    }

    @Test
    void envoyerAnnonce_neDevraitNotifierQuUneFois_unTuteurRattacheAPlusieursElevesDeLaClasse() {
        UUID classeId = UUID.randomUUID();
        Classe classe = new Classe();
        classe.setId(classeId);

        Eleve eleve1 = Eleve.builder().id(UUID.randomUUID()).build();
        Eleve eleve2 = Eleve.builder().id(UUID.randomUUID()).build();
        Inscription inscription1 = Inscription.builder().id(UUID.randomUUID()).eleve(eleve1).classe(classe).build();
        Inscription inscription2 = Inscription.builder().id(UUID.randomUUID()).eleve(eleve2).classe(classe).build();

        Utilisateur memeParent = utilisateurAvecContact("parent@test.fr", null);
        Tuteur tuteurEnfant1 = Tuteur.builder().id(UUID.randomUUID()).utilisateur(memeParent).build();
        Tuteur tuteurEnfant2 = Tuteur.builder().id(UUID.randomUUID()).utilisateur(memeParent).build();

        when(classeRepository.findById(classeId)).thenReturn(Optional.of(classe));
        when(inscriptionRepository.findByClasseIdAndStatut(classeId, StatutDossier.VALIDE))
                .thenReturn(List.of(inscription1, inscription2));
        when(tuteurRepository.findByEleveId(eleve1.getId())).thenReturn(List.of(tuteurEnfant1));
        when(tuteurRepository.findByEleveId(eleve2.getId())).thenReturn(List.of(tuteurEnfant2));
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(annonceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);

        Annonce annonce = notificationService.envoyerAnnonce(null, classeId, null, null, "Réunion parents-professeurs");

        assertThat(annonce.getPortee()).isEqualTo(PorteeAnnonce.CLASSE);
        assertThat(annonce.getNombreDestinataires()).isEqualTo(1);
        verify(emailGateway, org.mockito.Mockito.times(1)).envoyer(eq("parent@test.fr"), any(), any());
    }

    @Test
    void envoyerAnnonce_devraitCiblerTouteLEcole_siNiClasseNiNiveauRenseignes() {
        UUID anneeScolaireId = UUID.randomUUID();
        UUID classeId = UUID.randomUUID();
        Classe classe = new Classe();
        classe.setId(classeId);

        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).build();
        Inscription inscription = Inscription.builder().id(UUID.randomUUID()).eleve(eleve).classe(classe).build();
        Utilisateur parent = utilisateurAvecContact("parent2@test.fr", null);
        Tuteur tuteur = Tuteur.builder().id(UUID.randomUUID()).utilisateur(parent).build();

        when(classeRepository.findByAnneeScolaireIdAndEtablissementId(eq(anneeScolaireId), any())).thenReturn(List.of(classe));
        when(inscriptionRepository.findByClasseIdAndStatut(classeId, StatutDossier.VALIDE)).thenReturn(List.of(inscription));
        when(tuteurRepository.findByEleveId(eleve.getId())).thenReturn(List.of(tuteur));
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(annonceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailGateway.envoyer(any(), any(), any())).thenReturn(true);

        Annonce annonce = notificationService.envoyerAnnonce(null, null, null, anneeScolaireId, "Fermeture exceptionnelle");

        assertThat(annonce.getPortee()).isEqualTo(PorteeAnnonce.ETABLISSEMENT);
        assertThat(annonce.getNombreDestinataires()).isEqualTo(1);
    }
}
