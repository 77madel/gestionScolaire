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
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.taches.TacheAuto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Calcule la nuit les bulletins qui manquent (NOT-06), et rappelle le matin les notes à saisir (NOT-13). */
@Component
@RequiredArgsConstructor
@Slf4j
public class BulletinSchedulerJob {

    private final ParEcole parEcole;
    private final EtablissementRepository etablissementRepository;
    private final PeriodeRepository periodeRepository;
    private final ClasseRepository classeRepository;
    private final BulletinsService bulletins;
    private final RelancesNotesService relances;

    @Scheduled(cron = "0 0 2 * * *")
    public void calculerLesBulletins() {
        parEcole.executer(TacheAuto.CALCUL_BULLETINS, this::calculer);
    }

    @Scheduled(cron = "0 0 7 * * *")
    public void rappelerLesNotes() {
        parEcole.executer(TacheAuto.RAPPEL_NOTES, relances::rappeler);
    }

    /** Une période finie, ou en cours pour les classes dont toutes les notes sont là. Une classe en échec n'arrête pas les autres. */
    private void calculer() {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive).orElse(null);
        if (annee == null) {
            return;
        }
        LocalDate jour = LocalDate.now();
        int echecs = 0;
        for (Periode periode : periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId())) {
            if (periode.getDateDebut().isAfter(jour)) {
                continue;
            }
            for (Classe classe : classeRepository.findByAnneeScolaireId(annee.getId())) {
                try {
                    bulletins.completer(classe.getId(), periode.getId(), !periode.getDateFin().isAfter(jour));
                } catch (RuntimeException e) {
                    log.error("Bulletins de la classe {} pour la période {}", classe.getId(), periode.getId(), e);
                    echecs++;
                }
            }
        }
        if (echecs > 0) {
            throw new RegleGestionException(echecs == 1 ? "Un calcul de bulletins a échoué." : echecs + " calculs de bulletins ont échoué.");
        }
    }
}
