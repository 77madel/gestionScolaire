package com.gestionscolaire.bulletins;

import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.enums.DemiJournee;
import com.gestionscolaire.model.enums.TypeAbsence;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AbsenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Heures d'absence, retards et assiduité d'une classe sur une période (ABS-09). */
@Component
@RequiredArgsConstructor
class AssiduiteBulletins {

    private final AbsenceRepository absenceRepository;
    private final CreneauEdtRepository creneauRepository;
    private final AbsenceService absences;

    record Assiduite(BigDecimal heures, int retards, BigDecimal taux) {
    }

    Map<UUID, Assiduite> calculer(Classe classe, Periode p, Collection<UUID> eleves) {
        List<CreneauEdt> cours = creneauRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(classe.getId(), classe.getAnneeScolaire().getId(), TenantContext.get());
        Map<UUID, List<Absence>> parEleve = absenceRepository.deCesEleves(List.copyOf(eleves), p.getDateDebut(), p.getDateFin()).stream().collect(Collectors.groupingBy(a -> a.getEleve().getId()));
        Map<UUID, Assiduite> resultat = new HashMap<>();
        for (UUID eleve : eleves) {
            List<Absence> siennes = parEleve.getOrDefault(eleve, List.of());
            // Un même cours noté absent deux fois (au cours et à la demi-journée) ne compte qu'une fois.
            Set<String> manques = new HashSet<>();
            long minutes = 0;
            for (Absence a : siennes) {
                if (a.getType() == TypeAbsence.ABSENCE) {
                    for (CreneauEdt c : a.getCreneau() != null ? List.of(a.getCreneau()) : prevus(cours, a.getDate(), a.getDemiJournee())) {
                        if (manques.add(a.getDate() + " " + c.getHeureDebut())) {
                            minutes += Duration.between(c.getHeureDebut(), c.getHeureFin()).toMinutes();
                        }
                    }
                }
            }
            resultat.put(eleve, new Assiduite(BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 1, RoundingMode.HALF_UP), (int) siennes.stream().filter(a -> a.getType() == TypeAbsence.RETARD).count(),
                    BigDecimal.valueOf(absences.tauxAssiduiteSurPeriode(eleve, classe.getId(), classe.getAnneeScolaire().getId(), p.getDateDebut(), p.getDateFin()))));
        }
        return resultat;
    }

    private static List<CreneauEdt> prevus(List<CreneauEdt> cours, LocalDate jour, DemiJournee moitie) {
        return cours.stream().filter(c -> c.getJourSemaine().ordinal() == jour.getDayOfWeek().ordinal() && (moitie == null || DemiJournee.de(c.getHeureDebut()) == moitie)
                && !c.getEmploiDuTemps().getDateEffet().isAfter(jour) && (c.getEmploiDuTemps().getFinEffet() == null || !c.getEmploiDuTemps().getFinEffet().isBefore(jour))).toList();
    }
}
