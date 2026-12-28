package com.gestionscolaire.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.DemandeTransfertEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutDemandeTransfert;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.DemandeTransfertEleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.DemandeTransfertEleveServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Vérifie la règle centrale du transfert inter-établissement : rien ne bouge pour l'élève tant
 * que la destination n'a pas explicitement accepté, et seule la destination peut accepter/refuser.
 */
@ExtendWith(MockitoExtension.class)
class DemandeTransfertEleveServiceImplTest {

    @Mock private DemandeTransfertEleveRepository demandeTransfertEleveRepository;
    @Mock private EleveService eleveService;
    @Mock private SortieEleveService sortieEleveService;
    @Mock private EtablissementRepository etablissementRepository;
    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private SecurityService securityService;
    @Mock private JournalAuditService journalAuditService;
    @Mock private NotificationInterneService notificationInterneService;
    /** Vraie règle de compatibilité ; sans inscription connue, toute destination est acceptée. */
    @org.mockito.Spy private CompatibiliteTransfert compatibiliteTransfert = new CompatibiliteTransfert(
            org.mockito.Mockito.mock(com.gestionscolaire.repository.InscriptionRepository.class),
            org.mockito.Mockito.mock(com.gestionscolaire.repository.DecisionFinAnneeRepository.class));

    @InjectMocks
    private DemandeTransfertEleveServiceImpl demandeTransfertEleveService;

    private final UUID etablissementOrigineId = UUID.randomUUID();
    private final UUID etablissementDestinationId = UUID.randomUUID();

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    private Eleve eleve(UUID id, StatutScolarite statut) {
        return Eleve.builder().id(id).nom("Diallo").prenom("Awa")
                .dateNaissance(LocalDate.of(2010, 1, 1)).sexe(Sexe.F)
                .statutScolarite(statut).build();
    }

    @Test
    void proposer_devraitEchouer_siEleveDejaSorti() {
        TenantContext.set(etablissementOrigineId);
        UUID eleveId = UUID.randomUUID();
        when(eleveService.findById(eleveId)).thenReturn(eleve(eleveId, StatutScolarite.SORTI));

        assertThatThrownBy(() -> demandeTransfertEleveService.proposer(eleveId, etablissementDestinationId, null, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà quitté");
    }

    @Test
    void proposer_devraitEchouer_siUneDemandeEstDejaEnAttente() {
        TenantContext.set(etablissementOrigineId);
        UUID eleveId = UUID.randomUUID();
        when(eleveService.findById(eleveId)).thenReturn(eleve(eleveId, StatutScolarite.ACTIF));
        when(demandeTransfertEleveRepository.existsByEleveOrigineIdAndStatut(eleveId, StatutDemandeTransfert.EN_ATTENTE))
                .thenReturn(true);

        assertThatThrownBy(() -> demandeTransfertEleveService.proposer(eleveId, etablissementDestinationId, null, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà en attente");
    }

    @Test
    void proposer_devraitEchouer_siDestinationEstLOrigine() {
        TenantContext.set(etablissementOrigineId);
        UUID eleveId = UUID.randomUUID();
        when(eleveService.findById(eleveId)).thenReturn(eleve(eleveId, StatutScolarite.ACTIF));
        when(demandeTransfertEleveRepository.existsByEleveOrigineIdAndStatut(eleveId, StatutDemandeTransfert.EN_ATTENTE))
                .thenReturn(false);

        assertThatThrownBy(() -> demandeTransfertEleveService.proposer(eleveId, etablissementOrigineId, null, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("différent");
    }

    @Test
    void proposer_devraitEchouer_siEtablissementDestinationInactif() {
        TenantContext.set(etablissementOrigineId);
        UUID eleveId = UUID.randomUUID();
        when(eleveService.findById(eleveId)).thenReturn(eleve(eleveId, StatutScolarite.ACTIF));
        when(demandeTransfertEleveRepository.existsByEleveOrigineIdAndStatut(eleveId, StatutDemandeTransfert.EN_ATTENTE))
                .thenReturn(false);
        Etablissement destinationInactive = Etablissement.builder().id(etablissementDestinationId).statutActif(false).build();
        when(etablissementRepository.findById(etablissementDestinationId)).thenReturn(Optional.of(destinationInactive));

        assertThatThrownBy(() -> demandeTransfertEleveService.proposer(eleveId, etablissementDestinationId, null, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("pas actif");
    }

    @Test
    void accepter_devraitCreerUnNouvelEleveEtUneSortieCoteOrigine_etRestaurerLeTenantContext() {
        TenantContext.set(etablissementDestinationId);
        UUID demandeId = UUID.randomUUID();
        UUID eleveOrigineId = UUID.randomUUID();
        Utilisateur proposant = Utilisateur.builder().id(UUID.randomUUID()).build();
        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .id(demandeId).eleveOrigineId(eleveOrigineId)
                .etablissementOrigineId(etablissementOrigineId).etablissementDestinationId(etablissementDestinationId)
                .nom("Diallo").prenom("Awa").dateNaissance(LocalDate.of(2010, 1, 1)).sexe(Sexe.F)
                .statut(StatutDemandeTransfert.EN_ATTENTE).proposePar(proposant).dateProposition(LocalDateTime.now())
                .build();
        when(demandeTransfertEleveRepository.findById(demandeId)).thenReturn(Optional.of(demande));
        Utilisateur traitant = Utilisateur.builder().id(UUID.randomUUID()).build();
        when(utilisateurRepository.findById(traitant.getId())).thenReturn(Optional.of(traitant));
        Eleve eleveCree = eleve(UUID.randomUUID(), StatutScolarite.EN_ATTENTE_DECISION);
        when(eleveService.create(any())).thenReturn(eleveCree);
        Eleve eleveOrigine = eleve(eleveOrigineId, StatutScolarite.ACTIF);
        when(eleveService.findById(eleveOrigineId)).thenReturn(eleveOrigine);
        when(sortieEleveService.enregistrerSortie(any())).thenAnswer(inv -> inv.getArgument(0));
        when(demandeTransfertEleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DemandeTransfertEleve traitee = demandeTransfertEleveService.accepter(demandeId, traitant.getId());

        assertThat(traitee.getStatut()).isEqualTo(StatutDemandeTransfert.ACCEPTEE);
        assertThat(traitee.getTraiteePar()).isEqualTo(traitant);
        verify(eleveService).create(any());
        verify(sortieEleveService).enregistrerSortie(any(SortieEleve.class));
        // Le TenantContext doit être restauré à la destination après l'opération, malgré le
        // basculement temporaire vers l'origine effectué en interne.
        assertThat(TenantContext.get()).isEqualTo(etablissementDestinationId);
    }

    @Test
    void accepter_devraitEchouer_siAppelantNEstPasLaDestination() {
        TenantContext.set(etablissementOrigineId); // l'origine essaie d'accepter sa propre demande
        UUID demandeId = UUID.randomUUID();
        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .id(demandeId).etablissementOrigineId(etablissementOrigineId)
                .etablissementDestinationId(etablissementDestinationId).statut(StatutDemandeTransfert.EN_ATTENTE)
                .build();
        when(demandeTransfertEleveRepository.findById(demandeId)).thenReturn(Optional.of(demande));

        assertThatThrownBy(() -> demandeTransfertEleveService.accepter(demandeId, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("destinataire");
        verify(eleveService, never()).create(any());
    }

    @Test
    void accepter_devraitEchouer_siDejaTraitee() {
        TenantContext.set(etablissementDestinationId);
        UUID demandeId = UUID.randomUUID();
        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .id(demandeId).etablissementOrigineId(etablissementOrigineId)
                .etablissementDestinationId(etablissementDestinationId).statut(StatutDemandeTransfert.ACCEPTEE)
                .build();
        when(demandeTransfertEleveRepository.findById(demandeId)).thenReturn(Optional.of(demande));

        assertThatThrownBy(() -> demandeTransfertEleveService.accepter(demandeId, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà été traitée");
    }

    @Test
    void refuser_neDevraitAvoirAucunEffet_surLEleveDOrigine() {
        TenantContext.set(etablissementDestinationId);
        UUID demandeId = UUID.randomUUID();
        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .id(demandeId).etablissementOrigineId(etablissementOrigineId)
                .etablissementDestinationId(etablissementDestinationId).statut(StatutDemandeTransfert.EN_ATTENTE)
                .build();
        when(demandeTransfertEleveRepository.findById(demandeId)).thenReturn(Optional.of(demande));
        Utilisateur traitant = Utilisateur.builder().id(UUID.randomUUID()).build();
        when(utilisateurRepository.findById(traitant.getId())).thenReturn(Optional.of(traitant));
        when(demandeTransfertEleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DemandeTransfertEleve traitee = demandeTransfertEleveService.refuser(demandeId, traitant.getId(), "Effectif complet");

        assertThat(traitee.getStatut()).isEqualTo(StatutDemandeTransfert.REFUSEE);
        assertThat(traitee.getCommentaireReponse()).isEqualTo("Effectif complet");
        verify(eleveService, never()).create(any());
        verify(sortieEleveService, never()).enregistrerSortie(any());
    }

    @Test
    void annuler_devraitMarquerLaDemandeAnnulee_siAppelantEstLOrigine() {
        TenantContext.set(etablissementOrigineId);
        UUID demandeId = UUID.randomUUID();
        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .id(demandeId).etablissementOrigineId(etablissementOrigineId)
                .etablissementDestinationId(etablissementDestinationId).statut(StatutDemandeTransfert.EN_ATTENTE)
                .build();
        when(demandeTransfertEleveRepository.findById(demandeId)).thenReturn(Optional.of(demande));
        Utilisateur annulant = Utilisateur.builder().id(UUID.randomUUID()).build();
        when(utilisateurRepository.findById(annulant.getId())).thenReturn(Optional.of(annulant));
        when(demandeTransfertEleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DemandeTransfertEleve annulee = demandeTransfertEleveService.annuler(demandeId, annulant.getId());

        assertThat(annulee.getStatut()).isEqualTo(StatutDemandeTransfert.ANNULEE);
        assertThat(annulee.getTraiteePar()).isEqualTo(annulant);
    }

    @Test
    void annuler_devraitEchouer_siAppelantNEstPasLOrigine() {
        TenantContext.set(etablissementDestinationId); // la destination essaie d'annuler la demande reçue
        UUID demandeId = UUID.randomUUID();
        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .id(demandeId).etablissementOrigineId(etablissementOrigineId)
                .etablissementDestinationId(etablissementDestinationId).statut(StatutDemandeTransfert.EN_ATTENTE)
                .build();
        when(demandeTransfertEleveRepository.findById(demandeId)).thenReturn(Optional.of(demande));

        assertThatThrownBy(() -> demandeTransfertEleveService.annuler(demandeId, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("l'origine");
    }

    @Test
    void annuler_devraitEchouer_siDejaTraitee() {
        TenantContext.set(etablissementOrigineId);
        UUID demandeId = UUID.randomUUID();
        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .id(demandeId).etablissementOrigineId(etablissementOrigineId)
                .etablissementDestinationId(etablissementDestinationId).statut(StatutDemandeTransfert.ACCEPTEE)
                .build();
        when(demandeTransfertEleveRepository.findById(demandeId)).thenReturn(Optional.of(demande));

        assertThatThrownBy(() -> demandeTransfertEleveService.annuler(demandeId, UUID.randomUUID()))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("déjà été traitée");
    }
}
