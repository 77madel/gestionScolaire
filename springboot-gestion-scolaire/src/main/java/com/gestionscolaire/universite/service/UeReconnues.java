package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Equivalence;
import com.gestionscolaire.universite.model.EquivalenceUe;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.EquivalenceRepository;
import com.gestionscolaire.universite.repository.EquivalenceUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * UE qu'un étudiant n'a pas à suivre, parce qu'une décision les lui reconnaît (EF-ADM-10, RG-EVA-05). La décision vaut pour
 * sa formation, à partir de l'année où elle est enregistrée : ce qui a été noté avant ne change pas.
 */
@Component
@RequiredArgsConstructor
class UeReconnues {

    private final EquivalenceRepository equivalenceRepository;
    private final EquivalenceUeRepository ueRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final AnneeUniversitaireService anneeService;

    record UeReconnue(Equivalence decision, EquivalenceUe ue) {
    }

    static String cle(String code) {
        return code.toUpperCase(Locale.ROOT);
    }

    /** UE reconnues par code en majuscules, pour chaque inscription qui en a. */
    Map<UUID, Map<String, UeReconnue>> de(Collection<InscriptionUniversitaire> inscriptions) {
        if (inscriptions.isEmpty()) {
            return Map.of();
        }
        Map<UUID, InscriptionUniversitaire> parcours = inscriptionRepository.findByEleveIdIn(inscriptions.stream().map(InscriptionUniversitaire::getEleveId).collect(Collectors.toSet())).stream()
                .filter(i -> i.getStatut() != StatutInscription.ANNULEE).collect(Collectors.toMap(InscriptionUniversitaire::getId, Function.identity()));
        List<Equivalence> decisions = equivalenceRepository.findByInscriptionIdInOrderByDecideeLeAscSaisieLeAsc(parcours.keySet());
        if (decisions.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<EquivalenceUe>> ues = ueRepository.findByEquivalenceIdInOrderBySemestreAscCodeAsc(decisions.stream().map(Equivalence::getId).toList()).stream()
                .collect(Collectors.groupingBy(EquivalenceUe::getEquivalenceId));
        Map<UUID, List<Equivalence>> parEtudiant = decisions.stream().collect(Collectors.groupingBy(d -> parcours.get(d.getInscriptionId()).getEleveId()));
        Map<UUID, LocalDate> debuts = new HashMap<>();
        Map<UUID, Map<String, UeReconnue>> reconnues = new HashMap<>();
        for (InscriptionUniversitaire i : inscriptions) {
            for (Equivalence d : parEtudiant.getOrDefault(i.getEleveId(), List.of())) {
                InscriptionUniversitaire origine = parcours.get(d.getInscriptionId());
                if (origine.getFormationId().equals(i.getFormationId()) && !debut(debuts, origine).isAfter(debut(debuts, i))) {
                    ues.getOrDefault(d.getId(), List.of()).forEach(ue -> reconnues.computeIfAbsent(i.getId(), x -> new TreeMap<>()).putIfAbsent(cle(ue.getCode()), new UeReconnue(d, ue)));
                }
            }
        }
        return reconnues;
    }

    Map<String, UeReconnue> de(InscriptionUniversitaire inscription) {
        return de(List.of(inscription)).getOrDefault(inscription.getId(), Map.of());
    }

    /** Codes, en majuscules, des UE dont l'étudiant est dispensé. */
    Map<UUID, Set<String>> dispenses(Collection<UUID> inscriptionIds) {
        return de(inscriptionRepository.findAllById(inscriptionIds)).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().keySet()));
    }

    static boolean dispense(Map<UUID, Set<String>> dispenses, UUID inscriptionId, String codeUe) {
        return dispenses.getOrDefault(inscriptionId, Set.of()).contains(cle(codeUe));
    }

    private LocalDate debut(Map<UUID, LocalDate> debuts, InscriptionUniversitaire i) {
        return debuts.computeIfAbsent(i.getAnneeId(), id -> anneeService.annee(id).getDateDebut());
    }
}
