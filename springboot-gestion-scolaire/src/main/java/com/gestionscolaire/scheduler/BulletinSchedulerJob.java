package com.gestionscolaire.scheduler;

import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.BulletinService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Génère automatiquement le bulletin de chaque élève dès que la date de fin d'une période est
 * atteinte, pour l'année scolaire active - cf. NOT-06. Idempotent : BulletinService.genererPourClasse
 * ignore les élèves qui ont déjà un bulletin pour cette période, donc une exécution manquée (serveur
 * arrêté, etc.) se rattrape automatiquement à la prochaine exécution sans créer de doublons.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BulletinSchedulerJob {

    private final PeriodeRepository periodeRepository;
    private final ClasseRepository classeRepository;
    private final EtablissementRepository etablissementRepository;
    private final BulletinService bulletinService;

    /**
     * Tous les jours à 2h du matin : horaire creux, en dehors des heures de saisie des notes.
     * Pas de @Transactional ici : chaque appel à genererPourClasse garde sa propre transaction
     * (BulletinServiceImpl), pour qu'un échec isolé n'affecte jamais les classes déjà traitées.
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void genererBulletinsDesPeriodesTerminees() {
        // Multi-établissement (cf. V32__multi_etablissement.sql) : ce job n'est rattaché à aucune
        // requête HTTP, donc à aucun TenantContext par défaut ; on le pose nous-mêmes pour chaque
        // établissement traité, afin que les bulletins créés soient bien rattachés au bon établissement.
        for (Etablissement etablissement : etablissementRepository.findAll()) {
            try {
                TenantContext.set(etablissement.getId());
                genererPourEtablissement(etablissement);
            } catch (Exception e) {
                log.error("Échec de la génération automatique des bulletins pour l'établissement {}", etablissement.getId(), e);
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void genererPourEtablissement(Etablissement etablissement) {
        if (etablissement.getAnneeScolaireActive() == null) {
            return;
        }
        UUID anneeScolaireId = etablissement.getAnneeScolaireActive().getId();
        LocalDate aujourdHui = LocalDate.now();

        List<Periode> periodesTerminees = periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(anneeScolaireId)
                .stream()
                .filter(periode -> !periode.getDateFin().isAfter(aujourdHui))
                .toList();
        if (periodesTerminees.isEmpty()) {
            return;
        }

        List<Classe> classes = classeRepository.findByAnneeScolaireId(anneeScolaireId);
        for (Periode periode : periodesTerminees) {
            for (Classe classe : classes) {
                try {
                    bulletinService.genererPourClasse(classe.getId(), periode.getId());
                } catch (Exception e) {
                    log.error("Échec de la génération automatique des bulletins pour la classe {} / période {}",
                            classe.getId(), periode.getId(), e);
                }
            }
        }
    }
}
