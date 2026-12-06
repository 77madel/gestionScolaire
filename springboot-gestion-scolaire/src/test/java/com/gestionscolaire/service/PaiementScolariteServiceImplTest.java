package com.gestionscolaire.service;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.PaiementScolariteServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Year;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Le numéro de reçu n'est jamais fourni par le client (cf. PaiementScolariteController) :
 * enregistrerPaiement() doit toujours en générer un, scopé à l'établissement courant.
 */
@ExtendWith(MockitoExtension.class)
class PaiementScolariteServiceImplTest {

    @Mock
    private PaiementScolariteRepository paiementScolariteRepository;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private PaiementScolariteServiceImpl paiementScolariteService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    @Test
    void enregistrerPaiement_devraitGenererUnNumeroRecu_siAucunFourni() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(paiementScolariteRepository.countByEtablissementId(etablissementId)).thenReturn(0L);
        when(paiementScolariteRepository.existsByNumeroRecuAndEtablissementId(any(), eq(etablissementId))).thenReturn(false);
        when(paiementScolariteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaiementScolarite paiement = new PaiementScolarite();
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(paiement);

        assertThat(enregistre.getNumeroRecu()).isEqualTo("RECU-" + Year.now().getValue() + "-0001");
    }

    @Test
    void enregistrerPaiement_neDevraitPasEcraser_unNumeroDejaFourni() {
        when(paiementScolariteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaiementScolarite paiement = new PaiementScolarite();
        paiement.setNumeroRecu("RECU-PERSONNALISE");
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(paiement);

        assertThat(enregistre.getNumeroRecu()).isEqualTo("RECU-PERSONNALISE");
    }

    @Test
    void enregistrerPaiement_devraitReessayer_siLeCandidatExisteDeja() {
        UUID etablissementId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(paiementScolariteRepository.countByEtablissementId(etablissementId)).thenReturn(0L);
        when(paiementScolariteRepository.existsByNumeroRecuAndEtablissementId(any(), eq(etablissementId))).thenReturn(true, false);
        when(paiementScolariteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaiementScolarite paiement = new PaiementScolarite();
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(paiement);

        assertThat(enregistre.getNumeroRecu()).isEqualTo("RECU-" + Year.now().getValue() + "-0001");
    }

    @Test
    void restaurer_devraitRendreLePaiementDeNouveauVisible() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        PaiementScolarite paiement = new PaiementScolarite();
        paiement.setId(id);
        paiement.setEtablissementId(etablissementId);
        when(paiementScolariteRepository.restaurer(id, etablissementId)).thenReturn(1);
        when(paiementScolariteRepository.findById(id)).thenReturn(Optional.of(paiement));

        PaiementScolarite restaure = paiementScolariteService.restaurer(id);

        assertThat(restaure.getId()).isEqualTo(id);
    }

    @Test
    void restaurer_devraitEchouer_siAucunePaiementNAEteModifie() {
        UUID etablissementId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(paiementScolariteRepository.restaurer(id, etablissementId)).thenReturn(0);

        assertThatThrownBy(() -> paiementScolariteService.restaurer(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
