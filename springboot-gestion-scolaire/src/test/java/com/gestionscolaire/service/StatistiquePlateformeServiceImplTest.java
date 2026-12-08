package com.gestionscolaire.service;

import com.gestionscolaire.dto.ComptageRoleDto;
import com.gestionscolaire.dto.StatistiquesPlateformeDto;
import com.gestionscolaire.model.JournalAudit;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.StatistiquePlateformeServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * genererStatistiquesPlateforme agrège tous établissements confondus (cf. plan "Dashboard
 * SUPER_ADMIN"). Le point à vérifier n'est pas le câblage en soi mais l'ABSENCE de filtrage par
 * TenantContext (même esprit que JournalAuditServiceImplTest.findPourPlateforme).
 */
@ExtendWith(MockitoExtension.class)
class StatistiquePlateformeServiceImplTest {

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private PaiementScolariteRepository paiementScolariteRepository;

    @Mock
    private JournalAuditService journalAuditService;

    @InjectMocks
    private StatistiquePlateformeServiceImpl statistiquePlateformeService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    @Test
    void genererStatistiquesPlateforme_devraitAgregerTousLesEtablissements_memeAvecUnEtablissementCourantPositionne() {
        // Un ADMIN connecté ailleurs dans l'app positionne TenantContext - cette méthode ne doit
        // jamais s'en servir, contrairement aux autres statistiques (établissement courant).
        TenantContext.set(UUID.randomUUID());

        when(etablissementRepository.count()).thenReturn(12L);
        when(etablissementRepository.countByStatutActifTrue()).thenReturn(10L);
        List<ComptageRoleDto> comptesParRole = List.of(new ComptageRoleDto(Role.ADMINISTRATEUR, 12L),
                new ComptageRoleDto(Role.ELEVE, 500L));
        when(utilisateurRepository.compterParRolePourPlateforme()).thenReturn(comptesParRole);
        when(eleveRepository.count()).thenReturn(1240L);
        when(paiementScolariteRepository.count()).thenReturn(3000L);
        when(paiementScolariteRepository.sommeMontantsPourPlateforme()).thenReturn(new BigDecimal("15000000"));

        JournalAudit connexionEchouee = new JournalAudit();
        Page<JournalAudit> pageConnexionsEchouees = new org.springframework.data.domain.PageImpl<>(
                List.of(connexionEchouee), PageRequest.of(0, 1), 3);
        when(journalAuditService.findPourPlateforme(isNull(), isNull(), eq("CONNEXION_ECHOUEE"), isNull(), any(), isNull(), eq(PageRequest.of(0, 1))))
                .thenReturn(pageConnexionsEchouees);

        JournalAudit derniereAction = new JournalAudit();
        derniereAction.setId(UUID.randomUUID());
        derniereAction.setAction("CREATION_ELEVE");
        derniereAction.setEntiteConcernee("Eleve");
        Page<JournalAudit> pageDernieresActions = new org.springframework.data.domain.PageImpl<>(List.of(derniereAction));
        when(journalAuditService.findPourPlateforme(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(PageRequest.of(0, 5))))
                .thenReturn(pageDernieresActions);

        StatistiquesPlateformeDto resultat = statistiquePlateformeService.genererStatistiquesPlateforme();

        assertThat(resultat.nombreEtablissements()).isEqualTo(12L);
        assertThat(resultat.nombreEtablissementsActifs()).isEqualTo(10L);
        assertThat(resultat.comptesParRole()).isEqualTo(comptesParRole);
        assertThat(resultat.nombreEleves()).isEqualTo(1240L);
        assertThat(resultat.nombrePaiements()).isEqualTo(3000L);
        assertThat(resultat.montantTotalPaiements()).isEqualByComparingTo("15000000");
        assertThat(resultat.connexionsEchoueesDernieres24h()).isEqualTo(3L);
        assertThat(resultat.dernieresActions()).hasSize(1);
        assertThat(resultat.dernieresActions().get(0).action()).isEqualTo("CREATION_ELEVE");
    }
}
