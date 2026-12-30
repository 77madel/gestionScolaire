package com.gestionscolaire.edt;

import com.gestionscolaire.dto.EdtDtos.GrilleDto;
import com.gestionscolaire.dto.EdtDtos.PlageDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.GrilleHoraire;
import com.gestionscolaire.model.PlageHoraire;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.JourSemaine;
import com.gestionscolaire.model.enums.Vacation;
import com.gestionscolaire.repository.GrilleHoraireRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Heures de cours de la semaine : jours travaillés, demi-journées libres, pause du vendredi, double vacation (§ 2.2). */
@Service
@RequiredArgsConstructor
@Transactional
public class HoraireService {

    private static final LocalTime MIDI = LocalTime.of(13, 0);
    static final Comparator<PlageHoraire> ORDRE = Comparator.comparing(PlageHoraire::jour).thenComparing(PlageHoraire::debut);

    private final GrilleHoraireRepository repository;
    private final AuteurCourant auteur;

    /** Découpage en cours, tel qu'il s'applique à une classe. */
    record Semaine(int dureeMinutes, List<PlageHoraire> seances) {
    }

    @Transactional(readOnly = true)
    public List<GrilleDto> lister() {
        List<GrilleHoraire> grilles = new ArrayList<>(repository.findByEtablissementId(TenantContext.get()));
        if (grilles.stream().noneMatch(g -> g.getCycle() == null && g.getVacation() == Vacation.JOURNEE)) {
            grilles.add(0, depart());
        }
        return grilles.stream().sorted(Comparator.comparing(GrilleHoraire::getCycle, Comparator.nullsFirst(Comparator.naturalOrder())).thenComparing(GrilleHoraire::getVacation))
                .map(g -> new GrilleDto(g.getId(), g.getCycle(), g.getVacation(), g.getDureeMinutes(),
                        g.getPlages().stream().sorted(ORDRE).map(p -> new PlageDto(p.jour(), p.debut(), p.fin())).toList())).toList();
    }

    public List<GrilleDto> enregistrer(GrilleDto dto) {
        Set<PlageHoraire> plages = new LinkedHashSet<>();
        for (PlageDto p : dto.plages()) {
            PlageHoraire plage = new PlageHoraire(p.jour(), p.debut(), p.fin());
            if (!p.fin().isAfter(p.debut())) {
                throw new RegleGestionException("Le " + jour(p.jour()) + " : la fin doit être après le début.");
            }
            if (plages.stream().anyMatch(plage::chevauche)) {
                throw new RegleGestionException("Le " + jour(p.jour()) + " : deux plages se chevauchent.");
            }
            plages.add(plage);
        }
        if (decouper(plages, dto.dureeMinutes()).isEmpty()) {
            throw new RegleGestionException("Aucun cours de " + dto.dureeMinutes() + " minutes ne tient dans ces horaires.");
        }
        GrilleHoraire grille = repository.findByEtablissementId(TenantContext.get()).stream().filter(g -> g.getCycle() == dto.cycle() && g.getVacation() == dto.vacation()).findFirst()
                .orElseGet(() -> GrilleHoraire.builder().cycle(dto.cycle()).vacation(dto.vacation()).build());
        grille.setDureeMinutes(dto.dureeMinutes());
        grille.getPlages().clear();
        grille.getPlages().addAll(plages);
        repository.save(grille);
        auteur.tracer("HORAIRES_DE_COURS", "GrilleHoraire", grille.getId(), null, (dto.cycle() == null ? "Toute l'école" : dto.cycle().name()) + ", " + dto.vacation() + ", cours de " + dto.dureeMinutes() + " min");
        return lister();
    }

    public void supprimer(UUID id) {
        GrilleHoraire grille = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Horaires", id));
        repository.delete(grille);
        auteur.tracer("HORAIRES_DE_COURS", "GrilleHoraire", id, grille.getCycle() + ", " + grille.getVacation(), "retirés");
    }

    /** Horaires du cycle s'il en a, sinon ceux de l'école ; une demi-vacation sans horaires propres prend le matin ou l'après-midi de la journée. */
    @Transactional(readOnly = true)
    public List<GrilleHoraire> grilles() {
        return repository.findByEtablissementId(TenantContext.get());
    }

    static Semaine semaine(List<GrilleHoraire> grilles, Classe classe) {
        Cycle cycle = classe.getNiveau().getCycle();
        Vacation vacation = classe.getVacation();
        GrilleHoraire propre = trouver(grilles, cycle, vacation);
        if (propre != null) {
            return new Semaine(propre.getDureeMinutes(), decouper(propre.getPlages(), propre.getDureeMinutes()));
        }
        GrilleHoraire journee = trouver(grilles, cycle, Vacation.JOURNEE);
        GrilleHoraire g = journee == null ? depart() : journee;
        return new Semaine(g.getDureeMinutes(), decouper(g.getPlages(), g.getDureeMinutes()).stream()
                .filter(p -> vacation == Vacation.JOURNEE || (vacation == Vacation.MATIN) == p.debut().isBefore(MIDI)).toList());
    }

    private static GrilleHoraire trouver(List<GrilleHoraire> grilles, Cycle cycle, Vacation vacation) {
        return grilles.stream().filter(g -> g.getVacation() == vacation && (g.getCycle() == null || g.getCycle() == cycle))
                .max(Comparator.comparing(g -> g.getCycle() != null)).orElse(null);
    }

    /** Ce qui sert tant que l'école n'a rien réglé : du lundi au vendredi, 8 h à 12 h et 15 h à 17 h, sans cours le vendredi après-midi. */
    private static GrilleHoraire depart() {
        Set<PlageHoraire> plages = new LinkedHashSet<>();
        for (JourSemaine jour : List.of(JourSemaine.LUNDI, JourSemaine.MARDI, JourSemaine.MERCREDI, JourSemaine.JEUDI, JourSemaine.VENDREDI)) {
            plages.add(new PlageHoraire(jour, LocalTime.of(8, 0), LocalTime.of(12, 0)));
            if (jour != JourSemaine.VENDREDI) {
                plages.add(new PlageHoraire(jour, LocalTime.of(15, 0), LocalTime.of(17, 0)));
            }
        }
        return GrilleHoraire.builder().vacation(Vacation.JOURNEE).dureeMinutes(60).plages(plages).build();
    }

    static List<PlageHoraire> decouper(Set<PlageHoraire> plages, int minutes) {
        List<PlageHoraire> seances = new ArrayList<>();
        for (PlageHoraire p : plages) {
            int debut = p.debut().toSecondOfDay() / 60, fin = p.fin().toSecondOfDay() / 60;
            for (int m = debut; m + minutes <= fin; m += minutes) {
                seances.add(new PlageHoraire(p.jour(), LocalTime.ofSecondOfDay(m * 60L), LocalTime.ofSecondOfDay((m + minutes) * 60L)));
            }
        }
        seances.sort(ORDRE);
        return seances;
    }

    /** Null le dimanche. */
    static JourSemaine jour(java.time.LocalDate date) {
        int rang = date.getDayOfWeek().ordinal();
        return rang < JourSemaine.values().length ? JourSemaine.values()[rang] : null;
    }

    static String jour(JourSemaine jour) {
        return jour.name().toLowerCase();
    }
}
