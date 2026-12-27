package com.gestionscolaire.universite.service;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AffectationCours;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.HeureValidee;
import com.gestionscolaire.universite.model.ReglageVacation;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.StatutSeance;
import com.gestionscolaire.universite.model.TypeGroupe;
import com.gestionscolaire.universite.repository.AffectationCoursRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.HeureValideeRepository;
import com.gestionscolaire.universite.repository.ReglageVacationRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Heures prévues, faites et validées d'une année, par enseignant et par enseignement (EF-ENS-03, 05). */
@Component
@RequiredArgsConstructor
class ServiceEnseignants {

    private final GroupeRepository groupeRepository;
    private final AffectationCoursRepository affectationRepository;
    private final SeanceRepository seanceRepository;
    private final HeureValideeRepository heureRepository;
    private final EcRepository ecRepository;
    private final ReglageVacationRepository reglageRepository;
    private final VueSeances vue;

    /** Volumes en minutes ; validees comprend approuvees. */
    record Ligne(Ec ec, TypeGroupe type, List<String> groupes, String derogation, int prevues, int faites, int validees, int approuvees) {
    }

    private record Cle(UUID enseignantId, UUID ecId, TypeGroupe type) {
    }

    ReglageVacation reglage() {
        UUID id = TenantContext.get();
        return reglageRepository.findById(id).orElseGet(() -> ReglageVacation.builder().etablissementId(id).build());
    }

    /** Un groupe confié à plusieurs enseignants partage ses heures entre eux. */
    Map<UUID, List<Ligne>> lignes(UUID anneeId) {
        Map<UUID, Groupe> groupes = groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(anneeId).stream()
                .collect(Collectors.toMap(Groupe::getId, Function.identity()));
        List<AffectationCours> affectations = affectationRepository.findByGroupeIdIn(groupes.keySet());
        List<Seance> faites = seanceRepository.findByAnneeIdAndPublieeTrueAndOccupeTrueAndFinLessThanEqualOrderByDebutAsc(anneeId, LocalDateTime.now()).stream()
                .filter(s -> s.getStatut() == StatutSeance.FAITE).toList();
        Map<UUID, HeureValidee> validees = heureRepository.findByAnneeId(anneeId).stream().collect(Collectors.toMap(HeureValidee::getSeanceId, Function.identity()));
        Map<UUID, List<Groupe>> groupesDesSeances = vue.groupes(faites);
        Map<UUID, Ec> ecs = ecRepository.findAllById(Stream.concat(affectations.stream().map(AffectationCours::getEcId), faites.stream().map(Seance::getEcId)).distinct().toList())
                .stream().collect(Collectors.toMap(Ec::getId, Function.identity()));
        Map<String, Long> partages = affectations.stream().collect(Collectors.groupingBy(a -> a.getEcId() + "/" + a.getGroupeId(), Collectors.counting()));

        Map<Cle, List<AffectationCours>> affecteesPar = affectations.stream()
                .collect(Collectors.groupingBy(a -> new Cle(a.getEnseignantId(), a.getEcId(), groupes.get(a.getGroupeId()).getType())));
        Map<Cle, List<Seance>> faitesPar = faites.stream().collect(Collectors.groupingBy(s -> new Cle(s.getEnseignantId(), s.getEcId(), s.getType())));
        Map<UUID, List<Ligne>> lignes = new HashMap<>();
        Stream.concat(affecteesPar.keySet().stream(), faitesPar.keySet().stream()).distinct().forEach(cle -> {
            Ec ec = ecs.get(cle.ecId());
            List<AffectationCours> siennes = affecteesPar.getOrDefault(cle, List.of());
            List<Seance> seances = faitesPar.getOrDefault(cle, List.of());
            TreeSet<String> codes = siennes.stream().map(a -> groupes.get(a.getGroupeId()).getCode()).collect(Collectors.toCollection(TreeSet::new));
            seances.forEach(s -> groupesDesSeances.getOrDefault(s.getId(), List.of()).forEach(g -> codes.add(g.getCode())));
            lignes.computeIfAbsent(cle.enseignantId(), id -> new ArrayList<>()).add(new Ligne(ec, cle.type(), List.copyOf(codes),
                    siennes.stream().map(AffectationCours::getDerogation).filter(d -> d != null).distinct().reduce((a, b) -> a + " ; " + b).orElse(null),
                    siennes.stream().mapToInt(a -> part(ec, cle.type(), partages.get(a.getEcId() + "/" + a.getGroupeId()))).sum(),
                    seances.stream().mapToInt(Seance::minutes).sum(),
                    seances.stream().filter(s -> validees.containsKey(s.getId())).mapToInt(Seance::minutes).sum(),
                    seances.stream().filter(s -> validees.containsKey(s.getId()) && validees.get(s.getId()).getApprouveeLe() != null).mapToInt(Seance::minutes).sum()));
        });
        lignes.values().forEach(l -> l.sort(Comparator.comparing((Ligne x) -> x.ec().getCode()).thenComparing(Ligne::type)));
        return lignes;
    }

    /** Minutes de service prévues en plus si cet enseignant prend aussi ces groupes. */
    int ajout(UUID enseignantId, Ec ec, Collection<Groupe> groupes) {
        ReglageVacation reglage = reglage();
        List<AffectationCours> dejaFaites = affectationRepository.findByEcIdAndGroupeIdIn(ec.getId(), groupes.stream().map(Groupe::getId).toList());
        return groupes.stream().filter(g -> dejaFaites.stream().noneMatch(a -> a.getGroupeId().equals(g.getId()) && a.getEnseignantId().equals(enseignantId)))
                .mapToInt(g -> reglage.service(g.getType(), part(ec, g.getType(), 1 + dejaFaites.stream().filter(a -> a.getGroupeId().equals(g.getId())).count()))).sum();
    }

    private static int part(Ec ec, TypeGroupe type, long enseignants) {
        return Math.round(ReferentielPlanning.heuresPrevues(ec, type) * 60f / enseignants);
    }

    /** Minutes comptées avec le poids de chaque type. */
    int service(List<Ligne> lignes, ToIntFunction<Ligne> volume) {
        ReglageVacation reglage = reglage();
        return lignes.stream().mapToInt(l -> reglage.service(l.type(), volume.applyAsInt(l))).sum();
    }

    static double heures(long minutes) {
        return Math.round(minutes / 60d * 100) / 100d;
    }
}
