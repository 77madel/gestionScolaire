package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Maquette;
import com.gestionscolaire.universite.model.SemestreReconnu;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.SemestreReconnuRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.ScolariteDto.PrerequisManquantDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Prérequis qui manquent à un étudiant pour les UE de son année d'études : signalés ou bloquants, au choix de la formation (EF-MAQ-05). */
@Component
@RequiredArgsConstructor
class ControlePrerequis {

    private final UeRepository ueRepository;
    private final MaquetteRepository maquetteRepository;
    private final SemestreReconnuRepository reconnuRepository;
    private final UeJugees ueJugees;
    private final UeReconnues ueReconnues;

    enum Etat {
        /** Un jury l'a jugée, et elle n'est pas acquise. */
        NON_ACQUISE,
        /** Aucun résultat dans l'application : à vérifier, sans bloquer. */
        INCONNUE,
        /** Suivie la même année, au semestre précédent. */
        EN_COURS
    }

    /** Prérequis manquants, par UE. Celles qui sont acquises ou reconnues n'en demandent plus. */
    Map<UUID, List<PrerequisManquantDto>> manquants(InscriptionUniversitaire i, List<Ue> ues) {
        if (ues.stream().allMatch(ue -> ue.getPrerequis().isEmpty())) {
            return Map.of();
        }
        Map<UUID, Ue> maquette = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(i.getMaquetteId()).stream().collect(Collectors.toMap(Ue::getId, Function.identity()));
        Map<String, UeJugees.UeJugee> jugees = ueJugees.de(i);
        Set<String> reconnues = ueReconnues.de(i).keySet();
        Set<Integer> semestres = reconnuRepository.findByFormationIdAndEleveIdIn(i.getFormationId(), List.of(i.getEleveId())).stream().map(SemestreReconnu::getSemestre).collect(Collectors.toSet());
        Map<UUID, List<PrerequisManquantDto>> manquants = new HashMap<>();
        for (Ue ue : ues) {
            if (reconnues.contains(UeReconnues.cle(ue.getCode()))) {
                continue;
            }
            List<PrerequisManquantDto> siens = ue.getPrerequis().stream().map(maquette::get).filter(r -> !reconnues.contains(UeReconnues.cle(r.getCode())) && !semestres.contains(r.getSemestre()))
                    .filter(r -> !jugees.containsKey(UeReconnues.cle(r.getCode())) || !jugees.get(UeReconnues.cle(r.getCode())).acquise())
                    .sorted(Comparator.comparing(Ue::getSemestre).thenComparing(Ue::getCode)).map(r -> new PrerequisManquantDto(r.getCode(), r.getIntitule(), r.getSemestre(), etat(i, r, jugees).name())).toList();
            if (!siens.isEmpty()) {
                manquants.put(ue.getId(), siens);
            }
        }
        return manquants;
    }

    private static Etat etat(InscriptionUniversitaire i, Ue requise, Map<String, UeJugees.UeJugee> jugees) {
        if ((requise.getSemestre() + 1) / 2 == i.getNiveau()) {
            return Etat.EN_COURS;
        }
        return jugees.containsKey(UeReconnues.cle(requise.getCode())) ? Etat.NON_ACQUISE : Etat.INCONNUE;
    }

    /** Refuse ces UE à qui n'a pas acquis leurs prérequis, si la formation l'exige et que la direction ne l'a pas autorisé. */
    void exiger(InscriptionUniversitaire i, Collection<Ue> suivies) {
        Maquette maquette = maquetteRepository.findById(i.getMaquetteId()).orElseThrow();
        if (!maquette.getRegles().isPrerequisBloquants() || i.getPrerequisMotif() != null) {
            return;
        }
        Map<UUID, List<PrerequisManquantDto>> manquants = manquants(i, List.copyOf(suivies));
        List<String> refus = suivies.stream().filter(ue -> manquants.containsKey(ue.getId())).map(ue -> {
            String codes = manquants.get(ue.getId()).stream().filter(p -> p.etat().equals(Etat.NON_ACQUISE.name())).map(PrerequisManquantDto::code).collect(Collectors.joining(", "));
            return codes.isEmpty() ? null : ue.getCode() + " demande " + codes;
        }).filter(r -> r != null).toList();
        if (!refus.isEmpty()) {
            throw new RegleGestionException("Il manque un prérequis à cet étudiant : " + String.join(" ; ", refus) + ". La direction peut l'autoriser.");
        }
    }
}
