package com.gestionscolaire.service;

import com.gestionscolaire.model.JournalAudit;
import com.gestionscolaire.repository.JournalAuditRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.JournalAuditServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * findPourPlateforme alimente la vue SUPER_ADMIN "tous établissements" - cf. plan "Audit
 * plateforme". Deux points à vérifier : l'ABSENCE de TenantContext.get() dans le chemin
 * (contrairement à findByUtilisateur/findByEntite, cette méthode ne doit jamais substituer
 * l'établissement courant à celui demandé par l'appelant), et le fait que depuis/jusqua
 * n'atteignent JAMAIS le repository à null - PostgreSQL ne sait pas déterminer le type d'un
 * paramètre timestamp null utilisé seulement dans un "? IS NULL" (cf. JournalAuditRepository).
 */
@ExtendWith(MockitoExtension.class)
class JournalAuditServiceImplTest {

    @Mock
    private JournalAuditRepository journalAuditRepository;

    @InjectMocks
    private JournalAuditServiceImpl journalAuditService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    @Test
    void findPourPlateforme_devraitIgnorerLEtablissementCourant_etInterrogerCeluiDemandeExplicitement() {
        UUID etablissementCourant = UUID.randomUUID();
        UUID etablissementDemande = UUID.randomUUID();
        TenantContext.set(etablissementCourant);
        Pageable pageable = PageRequest.of(0, 20);
        Page<JournalAudit> pageAttendue = Page.empty();
        when(journalAuditRepository.rechercherPourPlateforme(
                eq(etablissementDemande), isNull(), isNull(), isNull(), any(), any(), eq(pageable)))
                .thenReturn(pageAttendue);

        Page<JournalAudit> resultat = journalAuditService.findPourPlateforme(
                etablissementDemande, null, null, null, null, null, pageable);

        assertThat(resultat).isSameAs(pageAttendue);
    }

    @Test
    void findPourPlateforme_devraitFonctionner_sansAucunEtablissementCourant() {
        // Un SUPER_ADMIN n'a pas d'établissement courant (TenantContext.get() == null) : la
        // méthode doit malgré tout renvoyer l'activité de TOUS les établissements.
        Pageable pageable = PageRequest.of(0, 20);
        LocalDateTime depuis = LocalDateTime.now().minusDays(7);
        Page<JournalAudit> pageAttendue = Page.empty();
        when(journalAuditRepository.rechercherPourPlateforme(
                isNull(), isNull(), eq("CONNEXION_REUSSIE"), isNull(), eq(depuis), any(), eq(pageable)))
                .thenReturn(pageAttendue);

        Page<JournalAudit> resultat = journalAuditService.findPourPlateforme(
                null, null, "CONNEXION_REUSSIE", null, depuis, null, pageable);

        assertThat(resultat).isSameAs(pageAttendue);
    }

    @Test
    void findPourPlateforme_neDevraitJamaisTransmettreDeBorneNulleAuRepository() {
        // Régression : un depuis/jusqua null transmis tel quel au repository fait échouer la
        // requête côté PostgreSQL ("could not determine data type of parameter") - cf. commentaire
        // sur JournalAuditRepository.rechercherPourPlateforme.
        Pageable pageable = PageRequest.of(0, 20);
        when(journalAuditRepository.rechercherPourPlateforme(any(), any(), any(), any(), any(), any(), eq(pageable)))
                .thenReturn(Page.empty());

        journalAuditService.findPourPlateforme(null, null, null, null, null, null, pageable);

        ArgumentCaptor<LocalDateTime> depuisCapture = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> jusquaCapture = ArgumentCaptor.forClass(LocalDateTime.class);
        org.mockito.Mockito.verify(journalAuditRepository).rechercherPourPlateforme(
                isNull(), isNull(), isNull(), isNull(), depuisCapture.capture(), jusquaCapture.capture(), eq(pageable));
        assertThat(depuisCapture.getValue()).isNotNull();
        assertThat(jusquaCapture.getValue()).isNotNull().isAfter(LocalDateTime.now().plusYears(1));
    }
}
