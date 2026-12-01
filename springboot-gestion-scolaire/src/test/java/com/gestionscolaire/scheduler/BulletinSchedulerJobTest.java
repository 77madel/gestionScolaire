package com.gestionscolaire.scheduler;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.service.BulletinService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Vérifie que les bulletins sont générés automatiquement pour chaque classe dès qu'une période est terminée - cf. NOT-06. */
@ExtendWith(MockitoExtension.class)
class BulletinSchedulerJobTest {

    @Mock
    private PeriodeRepository periodeRepository;

    @Mock
    private ClasseRepository classeRepository;

    @Mock
    private EtablissementRepository etablissementRepository;

    @Mock
    private BulletinService bulletinService;

    @InjectMocks
    private BulletinSchedulerJob bulletinSchedulerJob;

    private Etablissement construireEtablissement(UUID anneeScolaireId) {
        AnneeScolaire annee = new AnneeScolaire();
        annee.setId(anneeScolaireId);
        Etablissement etablissement = new Etablissement();
        etablissement.setAnneeScolaireActive(annee);
        return etablissement;
    }

    @Test
    void genererBulletinsDesPeriodesTerminees_devraitGenererPourChaqueClasseEtPeriodeTerminee() {
        UUID anneeScolaireId = UUID.randomUUID();
        when(etablissementRepository.findAll()).thenReturn(List.of(construireEtablissement(anneeScolaireId)));

        Periode periodeTerminee = Periode.builder().id(UUID.randomUUID()).dateFin(LocalDate.now().minusDays(1)).build();
        Periode periodeEnCours = Periode.builder().id(UUID.randomUUID()).dateFin(LocalDate.now().plusDays(10)).build();
        when(periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(anneeScolaireId))
                .thenReturn(List.of(periodeTerminee, periodeEnCours));

        Classe classeA = new Classe();
        classeA.setId(UUID.randomUUID());
        Classe classeB = new Classe();
        classeB.setId(UUID.randomUUID());
        when(classeRepository.findByAnneeScolaireId(anneeScolaireId)).thenReturn(List.of(classeA, classeB));

        bulletinSchedulerJob.genererBulletinsDesPeriodesTerminees();

        verify(bulletinService).genererPourClasse(classeA.getId(), periodeTerminee.getId());
        verify(bulletinService).genererPourClasse(classeB.getId(), periodeTerminee.getId());
        // La période encore en cours ne doit déclencher aucune génération.
        verify(bulletinService, never()).genererPourClasse(any(), eq(periodeEnCours.getId()));
    }

    @Test
    void genererBulletinsDesPeriodesTerminees_neDevraitRienFaire_siAucuneAnneeScolaireActive() {
        when(etablissementRepository.findAll()).thenReturn(List.of(new Etablissement()));

        bulletinSchedulerJob.genererBulletinsDesPeriodesTerminees();

        verify(bulletinService, never()).genererPourClasse(any(), any());
    }

    @Test
    void genererBulletinsDesPeriodesTerminees_devraitContinuer_siUneClasseEchoue() {
        UUID anneeScolaireId = UUID.randomUUID();
        when(etablissementRepository.findAll()).thenReturn(List.of(construireEtablissement(anneeScolaireId)));

        Periode periodeTerminee = Periode.builder().id(UUID.randomUUID()).dateFin(LocalDate.now()).build();
        when(periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(anneeScolaireId)).thenReturn(List.of(periodeTerminee));

        Classe classeEnErreur = new Classe();
        classeEnErreur.setId(UUID.randomUUID());
        Classe classeOk = new Classe();
        classeOk.setId(UUID.randomUUID());
        when(classeRepository.findByAnneeScolaireId(anneeScolaireId)).thenReturn(List.of(classeEnErreur, classeOk));

        when(bulletinService.genererPourClasse(classeEnErreur.getId(), periodeTerminee.getId()))
                .thenThrow(new RuntimeException("échec simulé"));

        bulletinSchedulerJob.genererBulletinsDesPeriodesTerminees();

        verify(bulletinService).genererPourClasse(classeOk.getId(), periodeTerminee.getId());
    }
}
