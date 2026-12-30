package com.gestionscolaire.scheduler;

import com.gestionscolaire.bulletins.BulletinsService;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.notes.RelancesNotesService;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.taches.SuiviTaches;
import com.gestionscolaire.taches.TacheAuto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Les bulletins qui manquent se calculent la nuit, dès qu'une période est finie (NOT-06). */
@ExtendWith(MockitoExtension.class)
class BulletinSchedulerJobTest {

    @Mock private PeriodeRepository periodes;
    @Mock private ClasseRepository classes;
    @Mock private EtablissementRepository etablissements;
    @Mock private BulletinsService bulletins;
    @Mock private RelancesNotesService relances;
    @Mock private SuiviTaches suivi;

    private final LocalDate jour = LocalDate.now();
    private final Etablissement ecole = new Etablissement();
    private BulletinSchedulerJob job;

    @BeforeEach
    void preparer() {
        ecole.setId(UUID.randomUUID());
        ecole.setStatutActif(true);
        ecole.setProfil(com.gestionscolaire.model.enums.ProfilEtablissement.FONDAMENTAL);
        AnneeScolaire annee = new AnneeScolaire();
        annee.setId(UUID.randomUUID());
        ecole.setAnneeScolaireActive(annee);
        when(etablissements.findAll()).thenReturn(List.of(ecole));
        lenient().when(etablissements.findById(ecole.getId())).thenReturn(Optional.of(ecole));
        job = new BulletinSchedulerJob(new ParEcole(etablissements, suivi), etablissements, periodes, classes, bulletins, relances);
    }

    @Test
    void chaqueClasseEstCalculee_etUnePeriodeEnCoursAttendToutesLesNotes() {
        Periode finie = periode(-60, -1), enCours = periode(0, 60), future = periode(61, 120);
        when(periodes.findByAnneeScolaireIdOrderByDateDebutAsc(any())).thenReturn(List.of(finie, enCours, future));
        Classe a = classe(), b = classe();
        when(classes.findByAnneeScolaireId(any())).thenReturn(List.of(a, b));

        job.calculerLesBulletins();

        for (Classe c : List.of(a, b)) {
            verify(bulletins).completer(c.getId(), finie.getId(), true);
            verify(bulletins).completer(c.getId(), enCours.getId(), false);
        }
        verify(bulletins, never()).completer(any(), eq(future.getId()), anyBoolean());
    }

    @Test
    void sansAnneeEnCoursRienNEstFait() {
        ecole.setAnneeScolaireActive(null);
        job.calculerLesBulletins();
        verifyNoInteractions(bulletins);
    }

    @Test
    void uneClasseEnErreurNArretePasLesAutres() {
        Periode finie = periode(-60, 0);
        when(periodes.findByAnneeScolaireIdOrderByDateDebutAsc(any())).thenReturn(List.of(finie));
        Classe enErreur = classe(), bonne = classe();
        when(classes.findByAnneeScolaireId(any())).thenReturn(List.of(enErreur, bonne));
        when(bulletins.completer(enErreur.getId(), finie.getId(), true)).thenThrow(new RegleGestionException("panne"));

        job.calculerLesBulletins();

        verify(bulletins).completer(bonne.getId(), finie.getId(), true);
        verify(suivi).echec(eq(TacheAuto.CALCUL_BULLETINS), any(RegleGestionException.class), eq(1));
        verify(suivi, never()).reussite(any());
    }

    private Periode periode(int debut, int fin) {
        return Periode.builder().id(UUID.randomUUID()).dateDebut(jour.plusDays(debut)).dateFin(jour.plusDays(fin)).build();
    }

    private static Classe classe() {
        Classe c = new Classe();
        c.setId(UUID.randomUUID());
        return c;
    }
}
