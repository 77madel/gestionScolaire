package com.gestionscolaire.service;

import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.StatutCarte;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.CarteEleveRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.SortieEleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.impl.SortieEleveServiceImpl;
import com.gestionscolaire.storage.StorageService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import com.gestionscolaire.exception.RegleGestionException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Une carte élève active ne doit pas rester utilisable après la sortie définitive de l'élève
 * - cf. règle de gestion SOR-03 (élève sorti : carte invalidée, plus compté dans l'effectif, plus appelable).
 */
@ExtendWith(MockitoExtension.class)
class SortieEleveServiceImplTest {

    @Mock
    private SortieEleveRepository sortieEleveRepository;

    @Mock
    private EleveRepository eleveRepository;

    @Mock
    private CarteEleveRepository carteEleveRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private SecurityService securityService;

    @InjectMocks
    private SortieEleveServiceImpl sortieEleveService;

    @Test
    void enregistrerSortie_devraitAnnulerLaCarteActive_siUneExiste() {
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).matricule("2026-00001").build();
        SortieEleve sortie = SortieEleve.builder().eleve(eleve).motif(MotifSortie.DEMISSION)
                .dateSortie(LocalDate.now()).build();
        CarteEleve carteActive = CarteEleve.builder().id(UUID.randomUUID()).eleve(eleve).statut(StatutCarte.ACTIVE).build();

        when(sortieEleveRepository.findByEleveId(eleve.getId())).thenReturn(Optional.empty());
        when(sortieEleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(carteEleveRepository.findByEleveIdAndStatut(eleve.getId(), StatutCarte.ACTIVE))
                .thenReturn(List.of(carteActive));

        sortieEleveService.enregistrerSortie(sortie);

        assertThat(eleve.getStatutScolarite()).isEqualTo(StatutScolarite.SORTI);
        ArgumentCaptor<CarteEleve> captor = ArgumentCaptor.forClass(CarteEleve.class);
        verify(carteEleveRepository, times(1)).save(captor.capture());
        assertThat(captor.getValue().getStatut()).isEqualTo(StatutCarte.ANNULEE);
    }

    @Test
    void enregistrerSortie_neDevraitRienAnnuler_siAucuneCarteActive() {
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).matricule("2026-00002").build();
        SortieEleve sortie = SortieEleve.builder().eleve(eleve).motif(MotifSortie.DIPLOME)
                .dateSortie(LocalDate.now()).build();

        when(sortieEleveRepository.findByEleveId(eleve.getId())).thenReturn(Optional.empty());
        when(sortieEleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(carteEleveRepository.findByEleveIdAndStatut(eleve.getId(), StatutCarte.ACTIVE)).thenReturn(List.of());

        sortieEleveService.enregistrerSortie(sortie);

        verify(carteEleveRepository, never()).save(any());
    }

    /** Étape 7 : le serveur refuse une date de sortie antérieure à l'inscription de l'élève. */
    @Test
    @Tag("etape-7")
    void enregistrerSortie_devraitRefuserUneDateAnterieureALInscription() {
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).matricule("2026-00002")
                .dateInscriptionInitiale(LocalDate.now().minusDays(10)).build();
        SortieEleve sortie = SortieEleve.builder().eleve(eleve).motif(MotifSortie.DEMISSION)
                .dateSortie(LocalDate.now().minusDays(11)).build();

        assertThatThrownBy(() -> sortieEleveService.enregistrerSortie(sortie))
                .isInstanceOf(RegleGestionException.class)
                .hasMessageContaining("ne peut pas précéder l'inscription");
        verify(sortieEleveRepository, never()).save(any());
    }

    @Test
    @Tag("etape-7")
    void enregistrerSortie_devraitAccepterLeJourMemeDeLInscription() {
        Eleve eleve = Eleve.builder().id(UUID.randomUUID()).matricule("2026-00003")
                .dateInscriptionInitiale(LocalDate.now().minusDays(10)).build();
        SortieEleve sortie = SortieEleve.builder().eleve(eleve).motif(MotifSortie.DEMISSION)
                .dateSortie(LocalDate.now().minusDays(10)).build();
        when(sortieEleveRepository.findByEleveId(eleve.getId())).thenReturn(Optional.empty());
        when(sortieEleveRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        sortieEleveService.enregistrerSortie(sortie);

        assertThat(eleve.getStatutScolarite()).isEqualTo(StatutScolarite.SORTI);
    }
}
