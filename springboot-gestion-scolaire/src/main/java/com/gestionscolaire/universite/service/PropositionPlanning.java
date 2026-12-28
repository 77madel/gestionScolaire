package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.Indisponibilite;
import com.gestionscolaire.universite.model.JourFerie;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.IndisponibiliteRepository;
import com.gestionscolaire.universite.repository.JourFerieRepository;
import com.gestionscolaire.universite.service.ControlePlanning.Creneau;
import com.gestionscolaire.universite.web.PlanningDtos.AffectationCoursDto;
import com.gestionscolaire.universite.web.PlanningDtos.CoursNonPlaceDto;
import com.gestionscolaire.universite.web.PlanningDtos.EcPlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.PropositionDemandeDto;
import com.gestionscolaire.universite.web.PlanningDtos.PropositionDto;
import com.gestionscolaire.universite.web.PlanningDtos.SemestrePlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.VolumeDto;
import com.gestionscolaire.universite.web.ScolariteDto.GroupeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Propose l'emploi du temps d'un semestre (EF-EDT-06) : les heures de la maquette qui restent à placer deviennent des
 * séances hebdomadaires, sans conflit. Elles ne sont pas publiées : le personnel les relit, les déplace ou les efface.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PropositionPlanning {

    private static final int DUREE_MIN_MINUTES = 30;

    private final PlanningService planning;
    private final AffectationCoursService affectations;
    private final ControlePlanning controle;
    private final ReferentielPlanning referentiel;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final GroupeRepository groupeRepository;
    private final SalleRepository salleRepository;
    private final JourFerieRepository jourFerieRepository;
    private final IndisponibiliteRepository indisponibiliteRepository;
    private final ContexteUniversite contexte;

    /** Un EC à donner à un groupe : minutes qui restent, et tous les groupes qui partagent des étudiants avec lui. */
    private static final class Cours {
        private final EcPlanningDto ec;
        private final Groupe groupe;
        private final UUID enseignantId;
        private final Set<UUID> lies;
        private final int attendus;
        private int reste;

        private Cours(EcPlanningDto ec, Groupe groupe, UUID enseignantId, Set<UUID> lies, int attendus, int reste) {
            this.ec = ec;
            this.groupe = groupe;
            this.enseignantId = enseignantId;
            this.lies = lies;
            this.attendus = attendus;
            this.reste = reste;
        }
    }

    /** Une place fixe dans la semaine : même jour, même heure, même salle. */
    private record Place(LocalTime debut, Salle salle, List<LocalDate> dates, double note) {
    }

    public PropositionDto proposer(PropositionDemandeDto dto) {
        anneeService.nonCloturee(dto.anneeId());
        Formation formation = structureService.formation(dto.formationId());
        contexte.verrouiller("PROPOSITION_PLANNING");
        List<LocalTime> heures = heures(dto);
        SemestrePlanningDto semestre = affectations.semestre(dto.anneeId(), dto.formationId(), dto.semestre());
        List<LocalDate> jours = jours(dto, semestre);
        List<CoursNonPlaceDto> restes = new ArrayList<>();
        List<Cours> cours = cours(semestre, restes);
        if (cours.isEmpty() && restes.isEmpty()) {
            throw new RegleGestionException("Toutes les heures de ce semestre sont déjà planifiées.");
        }
        List<Salle> salles = salleRepository.findByEtablissementId(TenantContext.get()).stream().sorted(Comparator.comparing(Salle::getCapacite)).toList();
        List<Creneau> occupes = new ArrayList<>(controle.occupes(jours.get(0).atStartOfDay(), jours.get(jours.size() - 1).atTime(LocalTime.MAX)));
        Map<UUID, List<Indisponibilite>> absences = indisponibiliteRepository.findByEnseignantIdIn(cours.stream().map(c -> c.enseignantId).collect(Collectors.toSet()))
                .stream().collect(Collectors.groupingBy(Indisponibilite::getEnseignantId));
        int nombre = 0;
        for (Cours c : cours) {
            nombre += placer(c, dto, heures, jours, salles, occupes, absences.getOrDefault(c.enseignantId, List.of()), restes);
        }
        if (nombre > 0) {
            contexte.tracer("PROPOSITION_PLANNING", "Formation", formation.getId(), null, "semestre " + dto.semestre() + " : " + nombre + " séances proposées");
        }
        return new PropositionDto(nombre, restes);
    }

    /** Efface toutes les séances du semestre que personne n'a encore vues. */
    public int effacer(UUID anneeId, UUID formationId, int semestre) {
        anneeService.nonCloturee(anneeId);
        Formation formation = structureService.formation(formationId);
        int nombre = planning.effacerBrouillons(anneeId, formationId, semestre);
        contexte.tracer("EFFACEMENT_BROUILLONS", "Formation", formation.getId(), "semestre " + semestre + " : " + nombre + " séances non publiées", null);
        return nombre;
    }

    // --- Ce qu'il y a à placer ---

    /** Les cours les plus difficiles d'abord : ceux qui réunissent le plus de groupes, puis ceux qui ont le plus d'heures. */
    private List<Cours> cours(SemestrePlanningDto semestre, List<CoursNonPlaceDto> restes) {
        Map<UUID, EcPlanningDto> ecs = semestre.ecs().stream().collect(Collectors.toMap(EcPlanningDto::id, Function.identity()));
        Map<UUID, GroupeDto> groupes = semestre.groupes().stream().collect(Collectors.toMap(GroupeDto::id, Function.identity()));
        Map<UUID, Groupe> entites = groupeRepository.findAllById(groupes.keySet()).stream().collect(Collectors.toMap(Groupe::getId, Function.identity()));
        Map<UUID, Set<UUID>> lies = new HashMap<>();
        List<Cours> cours = new ArrayList<>();
        for (VolumeDto v : semestre.volumes()) {
            int reste = (int) Math.round((v.prevues() - v.planifiees()) * 60);
            if (reste < DUREE_MIN_MINUTES) {
                continue;
            }
            Groupe groupe = entites.get(v.groupeId());
            UUID enseignant = semestre.affectations().stream().filter(a -> a.ecId().equals(v.ecId()) && a.groupeId().equals(v.groupeId()))
                    .map(AffectationCoursDto::enseignantId).filter(e -> semestre.enseignants().stream().anyMatch(actif -> actif.id().equals(e))).findFirst().orElse(null);
            if (enseignant == null) {
                restes.add(reste(ecs.get(v.ecId()), groupe, reste, "Aucun enseignant n'est affecté à ce cours."));
                continue;
            }
            GroupeDto g = groupes.get(v.groupeId());
            cours.add(new Cours(ecs.get(v.ecId()), groupe, enseignant, lies.computeIfAbsent(g.id(), id -> referentiel.groupesLies(List.of(groupe))),
                    g.effectif() > 0 ? g.effectif() : g.capacite(), reste));
        }
        cours.sort(Comparator.comparingInt((Cours c) -> -c.lies.size()).thenComparingInt(c -> -c.reste)
                .thenComparing(c -> c.ec.code()).thenComparing(c -> c.groupe.getCode()));
        return cours;
    }

    /** Débuts possibles dans la journée ; la pause n'est jamais entamée. */
    private static List<LocalTime> heures(PropositionDemandeDto dto) {
        boolean pause = dto.pauseDebut() != null && dto.pauseFin() != null;
        if (!dto.heureFin().isAfter(dto.heureDebut()) || pause && !dto.pauseFin().isAfter(dto.pauseDebut())) {
            throw new RegleGestionException("L'heure de fin doit suivre l'heure de début.");
        }
        List<LocalTime> heures = new ArrayList<>();
        int fin = minute(dto.heureFin());
        for (int debut = minute(dto.heureDebut()); debut + dto.duree() <= fin; ) {
            if (pause && debut < minute(dto.pauseFin()) && debut + dto.duree() > minute(dto.pauseDebut())) {
                debut = minute(dto.pauseFin());
                continue;
            }
            heures.add(LocalTime.ofSecondOfDay(debut * 60L));
            debut += dto.duree();
        }
        if (heures.isEmpty()) {
            throw new RegleGestionException("Une séance ne tient pas dans ces heures : allongez la journée ou raccourcissez les séances.");
        }
        return heures;
    }

    private static int minute(LocalTime heure) {
        return heure.getHour() * 60 + heure.getMinute();
    }

    /** Jours de cours à venir, dans la période du semestre. */
    private List<LocalDate> jours(PropositionDemandeDto dto, SemestrePlanningDto semestre) {
        if (semestre.periode() == null) {
            throw new RegleGestionException("Les dates de cours du semestre " + dto.semestre() + " manquent au calendrier de l'année.");
        }
        LocalDate demain = LocalDate.now().plusDays(1);
        LocalDate debut = semestre.periode().debut().isAfter(demain) ? semestre.periode().debut() : demain;
        List<JourFerie> feries = jourFerieRepository.findByEtablissementIdOrderByDebutAsc(TenantContext.get());
        List<LocalDate> jours = debut.isAfter(semestre.periode().fin()) ? List.of() : debut.datesUntil(semestre.periode().fin().plusDays(1))
                .filter(d -> dto.jours().contains(d.getDayOfWeek().getValue()))
                .filter(d -> feries.stream().noneMatch(f -> !d.isBefore(f.getDebut()) && !d.isAfter(f.getFin()))).toList();
        if (jours.isEmpty()) {
            throw new RegleGestionException("Il ne reste aucun jour de cours dans ce semestre.");
        }
        return jours;
    }

    // --- Placement ---

    private int placer(Cours c, PropositionDemandeDto dto, List<LocalTime> heures, List<LocalDate> jours, List<Salle> salles,
                       List<Creneau> occupes, List<Indisponibilite> absences, List<CoursNonPlaceDto> restes) {
        List<Salle> assezGrandes = salles.stream().filter(s -> s.getCapacite() >= c.attendus).toList();
        if (assezGrandes.isEmpty()) {
            restes.add(reste(c.ec, c.groupe, c.reste, "Aucune salle n'a " + c.attendus + " places."));
            return 0;
        }
        int nombre = 0;
        while (c.reste >= DUREE_MIN_MINUTES) {
            int duree = Math.min(dto.duree(), c.reste);
            Place place = meilleure(c, duree, heures, jours, assezGrandes, occupes, absences);
            if (place == null) {
                restes.add(reste(c.ec, c.groupe, c.reste, "Plus assez de créneaux libres."));
                break;
            }
            List<LocalDate> dates = place.dates().subList(0, Math.min(place.dates().size(), c.reste / duree));
            planning.placerProposition(c.groupe, c.ec.id(), c.enseignantId, place.salle(), dates, place.debut(), place.debut().plusMinutes(duree));
            for (LocalDate d : dates) {
                occupes.add(new Creneau(d.atTime(place.debut()), d.atTime(place.debut()).plusMinutes(duree), Set.of(place.salle().getId()),
                        Set.of(c.enseignantId), Set.of(c.groupe.getId())));
            }
            c.reste -= dates.size() * duree;
            nombre += dates.size();
        }
        return nombre;
    }

    /** La place qui accueille le plus de séances, dans la journée la moins chargée, puis la plus petite salle suffisante. */
    private static Place meilleure(Cours c, int duree, List<LocalTime> heures, List<LocalDate> jours, List<Salle> salles,
                                   List<Creneau> occupes, List<Indisponibilite> absences) {
        Map<LocalDate, List<Creneau>> parJour = occupes.stream().collect(Collectors.groupingBy(o -> o.debut().toLocalDate()));
        int voulues = c.reste / duree;
        Place meilleure = null;
        for (int jour : new TreeSet<>(jours.stream().map(d -> d.getDayOfWeek().getValue()).toList())) {
            List<LocalDate> semaines = jours.stream().filter(d -> d.getDayOfWeek().getValue() == jour).toList();
            for (LocalTime heure : heures) {
                List<LocalDate> libres = semaines.stream().filter(d -> {
                    LocalDateTime debut = d.atTime(heure);
                    LocalDateTime fin = debut.plusMinutes(duree);
                    return absences.stream().noneMatch(a -> a.touche(debut, fin)) && parJour.getOrDefault(d, List.of()).stream()
                            .noneMatch(o -> o.chevauche(debut, fin) && (o.enseignants().contains(c.enseignantId) || o.groupes().stream().anyMatch(c.lies::contains)));
                }).toList();
                if (libres.isEmpty()) {
                    continue;
                }
                double charge = libres.stream().mapToLong(d -> parJour.getOrDefault(d, List.of()).stream()
                        .filter(o -> o.enseignants().contains(c.enseignantId) || o.groupes().stream().anyMatch(c.lies::contains)).count()).average().orElse(0);
                for (Salle salle : salles) {
                    List<LocalDate> dates = libres.stream().filter(d -> parJour.getOrDefault(d, List.of()).stream()
                            .noneMatch(o -> o.salles().contains(salle.getId()) && o.chevauche(d.atTime(heure), d.atTime(heure).plusMinutes(duree)))).toList();
                    double note = Math.min(dates.size(), voulues) * 10 - charge;
                    if (!dates.isEmpty() && (meilleure == null || note > meilleure.note())) {
                        meilleure = new Place(heure, salle, dates, note);
                    }
                    if (dates.size() == libres.size()) {
                        break;
                    }
                }
            }
        }
        return meilleure;
    }

    private static CoursNonPlaceDto reste(EcPlanningDto ec, Groupe groupe, int minutes, String raison) {
        return new CoursNonPlaceDto(ec.intitule(), ReferentielPlanning.nommer(groupe.getType(), List.of(groupe.getCode())), ControlePlanning.heures(minutes), raison);
    }
}
