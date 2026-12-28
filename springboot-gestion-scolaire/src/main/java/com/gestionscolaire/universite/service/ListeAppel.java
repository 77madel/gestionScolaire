package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUe;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SeanceGroupe;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.InscriptionUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.SeanceGroupeRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Étudiants attendus à une séance : les inscrits actifs de ses groupes, sans ceux qui n'ont pas choisi une UE optionnelle ou à qui l'UE est reconnue (EF-PRE-01). */
@Component
@RequiredArgsConstructor
class ListeAppel {

    private final SeanceGroupeRepository seanceGroupeRepository;
    private final GroupeMembreRepository membreRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final InscriptionUeRepository inscriptionUeRepository;
    private final EcRepository ecRepository;
    private final UeRepository ueRepository;
    private final EleveRepository eleveRepository;
    private final SituationService situationService;
    private final UeReconnues ueReconnues;

    /** Inscriptions attendues, par séance. */
    Map<UUID, List<UUID>> attendus(Collection<Seance> seances) {
        Map<UUID, List<UUID>> groupes = seanceGroupeRepository.findBySeanceIdIn(seances.stream().map(Seance::getId).toList()).stream()
                .collect(Collectors.groupingBy(SeanceGroupe::getSeanceId, Collectors.mapping(SeanceGroupe::getGroupeId, Collectors.toList())));
        Map<UUID, List<UUID>> membres = membreRepository.findByGroupeIdIn(groupes.values().stream().flatMap(List::stream).distinct().toList()).stream()
                .collect(Collectors.groupingBy(GroupeMembre::getGroupeId, Collectors.mapping(GroupeMembre::getInscriptionId, Collectors.toList())));
        Set<UUID> actives = actives(membres.values().stream().flatMap(List::stream).distinct().toList());
        Map<UUID, Ue> ues = ues(seances);
        Map<UUID, Set<String>> choix = ues.values().stream().noneMatch(ue -> ue.getNature() == NatureUe.OPTIONNELLE) ? Map.of() : choix(actives);
        Map<UUID, Set<String>> dispenses = ueReconnues.dispenses(actives);
        Map<UUID, List<UUID>> attendus = new HashMap<>();
        for (Seance s : seances) {
            Ue ue = ues.get(s.getEcId());
            attendus.put(s.getId(), groupes.getOrDefault(s.getId(), List.of()).stream().flatMap(g -> membres.getOrDefault(g, List.of()).stream()).distinct()
                    .filter(actives::contains).filter(i -> ue.getNature() != NatureUe.OPTIONNELLE || choix.getOrDefault(i, Set.of()).contains(ue.getCode()))
                    .filter(i -> !UeReconnues.dispense(dispenses, i, ue.getCode())).toList());
        }
        return attendus;
    }

    /** Inscriptions validées dont l'étudiant est présent. */
    Set<UUID> actives(Collection<UUID> inscriptionIds) {
        List<InscriptionUniversitaire> validees = inscriptionRepository.findAllById(inscriptionIds).stream()
                .filter(i -> i.getStatut() == StatutInscription.VALIDEE).toList();
        Map<UUID, Eleve> presents = situationService.presents(
                eleveRepository.findAllById(validees.stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()));
        return validees.stream().filter(i -> presents.containsKey(i.getEleveId())).map(InscriptionUniversitaire::getId).collect(Collectors.toSet());
    }

    /** UE de chaque EC enseigné dans ces séances. */
    private Map<UUID, Ue> ues(Collection<Seance> seances) {
        List<Ec> ecs = ecRepository.findAllById(seances.stream().map(Seance::getEcId).distinct().toList());
        Map<UUID, Ue> ues = ueRepository.findAllById(ecs.stream().map(Ec::getUeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Ue::getId, Function.identity()));
        return ecs.stream().collect(Collectors.toMap(Ec::getId, ec -> ues.get(ec.getUeId())));
    }

    /** Codes des UE choisies, par inscription. */
    Map<UUID, Set<String>> choix(Collection<UUID> inscriptionIds) {
        List<InscriptionUe> choisies = inscriptionUeRepository.findByInscriptionIdIn(inscriptionIds);
        Map<UUID, String> codes = ueRepository.findAllById(choisies.stream().map(InscriptionUe::getUeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Ue::getId, Ue::getCode));
        return choisies.stream().collect(Collectors.groupingBy(InscriptionUe::getInscriptionId,
                Collectors.mapping(c -> codes.get(c.getUeId()), Collectors.toSet())));
    }
}
