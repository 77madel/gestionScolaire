package com.gestionscolaire.pilotage;

import com.gestionscolaire.dto.PilotageEcoleDtos.SemaineDto;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.AppelClasseRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;

/** Absences comptées sur les appels vraiment faits : un cours sans appel ne dit rien, ni présent ni absent. */
@Component
@RequiredArgsConstructor
class Presences {

    private final AppelClasseRepository appelRepository;
    private final AbsenceRepository absenceRepository;

    /** taux : pourcentage à une décimale, vide sans aucun élève attendu. */
    record Compte(long absences, long attendues) {
        Double taux() {
            return attendues == 0 ? null : Math.round(1000.0 * absences / attendues) / 10.0;
        }
    }

    Compte entre(LocalDate du, LocalDate au) {
        return compter(du, au, l -> "").getOrDefault("", new Compte(0, 0));
    }

    Map<UUID, Compte> parClasse(LocalDate du, LocalDate au) {
        return compter(du, au, l -> (UUID) l[1]);
    }

    /** De la plus ancienne à celle en cours. */
    List<SemaineDto> semaines(int nombre, LocalDate debut) {
        LocalDate jour = LocalDate.now(), premier = jour.with(DayOfWeek.MONDAY).minusWeeks(nombre - 1L);
        Map<LocalDate, Compte> comptes = compter(premier, jour, l -> ((LocalDate) l[0]).with(DayOfWeek.MONDAY));
        return premier.datesUntil(jour.plusDays(1), java.time.Period.ofWeeks(1)).filter(lundi -> !lundi.plusDays(6).isBefore(debut)).map(lundi -> {
            Compte c = comptes.getOrDefault(lundi, new Compte(0, 0));
            return new SemaineDto(lundi, c.absences(), c.attendues(), c.taux());
        }).toList();
    }

    private <C> Map<C, Compte> compter(LocalDate du, LocalDate au, Function<Object[], C> cle) {
        Map<C, Compte> comptes = new HashMap<>();
        appelRepository.attendus(TenantContext.get(), du, au).forEach(l -> comptes.merge(cle.apply(l), new Compte(0, ((Number) l[2]).longValue()), Presences::ajouter));
        absenceRepository.auxAppels(TenantContext.get(), du, au).forEach(l -> comptes.merge(cle.apply(l), new Compte(((Number) l[2]).longValue(), 0), Presences::ajouter));
        return comptes;
    }

    private static Compte ajouter(Compte a, Compte b) {
        return new Compte(a.absences() + b.absences(), a.attendues() + b.attendues());
    }
}
