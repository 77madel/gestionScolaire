package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.Indisponibilite;
import com.gestionscolaire.universite.model.JourFerie;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SeanceGroupe;
import com.gestionscolaire.universite.model.StatutSeance;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.IndisponibiliteRepository;
import com.gestionscolaire.universite.repository.JourFerieRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.web.PlanningDtos.GroupeSeanceDto;
import com.gestionscolaire.universite.web.PlanningDtos.JourFerieDto;
import com.gestionscolaire.universite.web.PlanningDtos.PeriodeCoursDto;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Présente des séances avec leurs libellés, sans relire la base pour chacune. */
@Component
@RequiredArgsConstructor
class VueSeances {

    private final SeanceRepository seanceRepository;
    private final SeanceGroupeRepository seanceGroupeRepository;
    private final GroupeRepository groupeRepository;
    private final EcRepository ecRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final JourFerieRepository jourFerieRepository;
    private final IndisponibiliteRepository indisponibiliteRepository;
    private final ReferentielPlanning referentiel;

    List<SeanceDto> presenter(Collection<Seance> seances) {
        Map<UUID, Ec> ecs = ecRepository.findAllById(ids(seances, Seance::getEcId)).stream().collect(Collectors.toMap(Ec::getId, Function.identity()));
        Map<UUID, Enseignant> enseignants = enseignantRepository.findAllById(ids(seances, Seance::getEnseignantId)).stream()
                .collect(Collectors.toMap(Enseignant::getId, Function.identity()));
        Map<UUID, Salle> salles = salleRepository.findAllById(ids(seances, Seance::getSalleId)).stream()
                .collect(Collectors.toMap(Salle::getId, Function.identity()));
        Map<UUID, List<Groupe>> groupes = groupes(seances);
        List<JourFerie> joursFeries = jourFerieRepository.findByEtablissementIdOrderByDebutAsc(TenantContext.get());
        Map<UUID, List<Indisponibilite>> indisponibilites = indisponibiliteRepository.findByEnseignantIdIn(enseignants.keySet()).stream()
                .collect(Collectors.groupingBy(Indisponibilite::getEnseignantId));
        Map<UUID, LocalDateTime> origines = seanceRepository.findAllById(ids(seances, Seance::getOrigineId)).stream()
                .collect(Collectors.toMap(Seance::getId, Seance::getDebut));
        Map<UUID, LocalDateTime> rattrapages = seanceRepository.findByOrigineIdIn(ids(seances, Seance::getId)).stream().filter(Seance::isOccupe)
                .collect(Collectors.toMap(Seance::getOrigineId, Seance::getDebut));
        Map<String, PeriodeCoursDto> periodes = new HashMap<>();
        return seances.stream().map(s -> {
            Ec ec = ecs.get(s.getEcId());
            List<Groupe> siens = groupes.getOrDefault(s.getId(), List.of());
            List<String> alertes = new ArrayList<>();
            if (s.getStatut() == StatutSeance.PLANIFIEE) {
                String contrainte = ControlePlanning.contrainte(joursFeries, indisponibilites.getOrDefault(s.getEnseignantId(), List.of()), s.getDebut(), s.getFin());
                if (contrainte != null) {
                    alertes.add(contrainte);
                }
                siens.stream().findFirst().map(g -> periodes.computeIfAbsent(g.getFormationId() + "/" + g.getSemestre(), cle -> {
                    PeriodeCoursDto p = referentiel.periode(s.getAnneeId(), g.getFormationId(), g.getSemestre());
                    return p == null ? new PeriodeCoursDto(LocalDate.MAX, LocalDate.MIN) : p;
                })).filter(p -> ControlePlanning.horsPeriode(p, s.getDebut().toLocalDate()))
                        .ifPresent(p -> alertes.add("En dehors des dates de cours du semestre."));
            }
            return new SeanceDto(s.getId(), s.getSerieId(), s.getEcId(), ec.getCode(), ec.getIntitule(), s.getType(), s.getEnseignantId(),
                    ReferentielPlanning.nom(enseignants.get(s.getEnseignantId())), s.getSalleId(), salles.get(s.getSalleId()).getNom(),
                    siens.stream().map(g -> new GroupeSeanceDto(g.getId(), g.getType(), g.getCode(), g.getFormationId(), g.getSemestre())).toList(),
                    s.getDebut(), s.getFin(), s.getStatut(), s.isPubliee(), s.getRemplacement(), s.getMotif(),
                    origines.get(s.getOrigineId()), rattrapages.get(s.getId()), alertes);
        }).toList();
    }

    SeanceDto presenter(Seance seance) {
        return presenter(List.of(seance)).get(0);
    }

    Map<UUID, List<Groupe>> groupes(Collection<Seance> seances) {
        List<SeanceGroupe> liens = seanceGroupeRepository.findBySeanceIdIn(ids(seances, Seance::getId));
        Map<UUID, Groupe> groupes = groupeRepository.findAllById(liens.stream().map(SeanceGroupe::getGroupeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Groupe::getId, Function.identity()));
        return liens.stream().sorted(Comparator.comparing(l -> groupes.get(l.getGroupeId()).getCode()))
                .collect(Collectors.groupingBy(SeanceGroupe::getSeanceId, Collectors.mapping(l -> groupes.get(l.getGroupeId()), Collectors.toList())));
    }

    List<JourFerieDto> joursFeries(LocalDate du, LocalDate au) {
        return jourFerieRepository.findByEtablissementIdOrderByDebutAsc(TenantContext.get()).stream()
                .filter(j -> !j.getDebut().isAfter(au) && !j.getFin().isBefore(du))
                .map(j -> new JourFerieDto(j.getId(), j.getLibelle(), j.getDebut(), j.getFin())).toList();
    }

    private static List<UUID> ids(Collection<Seance> seances, Function<Seance, UUID> champ) {
        return seances.stream().map(champ).filter(Objects::nonNull).distinct().toList();
    }
}
