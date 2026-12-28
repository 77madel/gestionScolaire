package com.gestionscolaire.service;

import com.gestionscolaire.dto.RepartitionCategorieDepenseDto;
import com.gestionscolaire.dto.StatistiqueDepenseDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Depense;
import com.gestionscolaire.model.enums.CategorieDepense;
import com.gestionscolaire.repository.DepenseRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.impl.DepenseServiceImpl;
import com.gestionscolaire.storage.StorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepenseServiceImplTest {

    @Mock
    private DepenseRepository depenseRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private DepenseServiceImpl depenseService;

    @AfterEach
    void nettoyerTenantContext() {
        TenantContext.clear();
    }

    /** Sans ça, chaque modification du libellé/montant aurait silencieusement déliè le justificatif déjà envoyé. */
    @Test
    void update_neDevraitPasEffacer_leJustificatifExistant() {
        UUID id = UUID.randomUUID();
        Depense existante = new Depense();
        existante.setId(id);
        existante.setCheminJustificatif("depenses/abc.pdf");
        existante.setNomFichierJustificatif("facture.pdf");
        when(depenseRepository.findById(id)).thenReturn(Optional.of(existante));
        when(depenseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Depense miseAJour = new Depense();
        miseAJour.setLibelle("Facture électricité");
        miseAJour.setMontant(new BigDecimal("15000"));

        Depense resultat = depenseService.update(id, miseAJour);

        assertThat(resultat.getCheminJustificatif()).isEqualTo("depenses/abc.pdf");
        assertThat(resultat.getNomFichierJustificatif()).isEqualTo("facture.pdf");
    }

    @Test
    void uploaderJustificatif_devraitRefuser_unFormatNonSupporte() {
        UUID id = UUID.randomUUID();
        Depense depense = new Depense();
        depense.setId(id);
        when(depenseRepository.findById(id)).thenReturn(Optional.of(depense));

        MockMultipartFile fichier = new MockMultipartFile("fichier", "facture.docx", "application/msword", "contenu".getBytes());

        assertThatThrownBy(() -> depenseService.uploaderJustificatif(id, fichier))
                .isInstanceOf(RegleGestionException.class);
    }

    @Test
    void uploaderJustificatif_devraitEnregistrerLeFichier_siFormatValide() {
        UUID id = UUID.randomUUID();
        Depense depense = new Depense();
        depense.setId(id);
        when(depenseRepository.findById(id)).thenReturn(Optional.of(depense));
        when(storageService.sauvegarder(org.mockito.ArgumentMatchers.eq("depenses"), any(), any()))
                .thenReturn("depenses/genere.pdf");
        when(depenseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MockMultipartFile fichier = new MockMultipartFile("fichier", "facture.pdf", "application/pdf", "%PDF-1.4 contenu".getBytes());

        Depense resultat = depenseService.uploaderJustificatif(id, fichier);

        assertThat(resultat.getCheminJustificatif()).isEqualTo("depenses/genere.pdf");
        assertThat(resultat.getNomFichierJustificatif()).isEqualTo("facture.pdf");
    }

    @Test
    void findById_devraitEchouer_siDepenseInexistante() {
        UUID id = UUID.randomUUID();
        when(depenseRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> depenseService.findById(id)).isInstanceOf(ResourceNotFoundException.class);
    }

    /** Le total doit être la somme de toutes les catégories, pas seulement la première. */
    @Test
    void statistiques_devraitSommerToutesLesCategories() {
        UUID etablissementId = UUID.randomUUID();
        UUID anneeScolaireId = UUID.randomUUID();
        TenantContext.set(etablissementId);
        when(depenseRepository.sommerParCategorie(anneeScolaireId, etablissementId)).thenReturn(List.of(
                new RepartitionCategorieDepenseDto(CategorieDepense.SALAIRE, new BigDecimal("300000")),
                new RepartitionCategorieDepenseDto(CategorieDepense.FACTURE, new BigDecimal("50000"))));

        StatistiqueDepenseDto stats = depenseService.statistiques(anneeScolaireId);

        assertThat(stats.totalDepenses()).isEqualByComparingTo("350000");
        assertThat(stats.repartitionParCategorie()).hasSize(2);
    }
}
