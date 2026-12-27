package com.gestionscolaire.universite.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.LigneProcesVerbal;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.repository.LigneProcesVerbalRepository;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatUeDto;
import com.gestionscolaire.universite.web.JuryDtos.LignePvDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** UE sur lesquelles un jury de la formation s'est prononcé pour un étudiant. */
@Component
@RequiredArgsConstructor
class UeJugees {

    private final LigneProcesVerbalRepository ligneRepository;
    private final ProcesVerbalRepository pvRepository;
    private final JuryRepository juryRepository;
    private final ObjectMapper json;

    record UeJugee(ResultatUeDto ue, int semestre, ProcesVerbal pv, boolean acquise) {
    }

    /** Dernier jugement de chaque UE, par code en majuscules. Une UE acquise un jour l'est pour de bon (RG-EVA-05). */
    Map<String, UeJugee> de(InscriptionUniversitaire inscription) {
        List<LigneProcesVerbal> lignes = ligneRepository.enVigueur(List.of(inscription.getEleveId()));
        Map<UUID, ProcesVerbal> pvs = pvRepository.findAllById(lignes.stream().map(LigneProcesVerbal::getPvId).toList()).stream().collect(Collectors.toMap(ProcesVerbal::getId, Function.identity()));
        Map<UUID, Jury> jurys = juryRepository.findAllById(pvs.values().stream().map(ProcesVerbal::getJuryId).toList()).stream()
                .filter(j -> j.getFormationId().equals(inscription.getFormationId())).collect(Collectors.toMap(Jury::getId, Function.identity()));
        Map<String, UeJugee> jugees = new TreeMap<>();
        lignes.stream().filter(l -> jurys.containsKey(pvs.get(l.getPvId()).getJuryId())).sorted(Comparator.comparing(l -> pvs.get(l.getPvId()).getSigneLe())).forEach(l -> {
            ProcesVerbal pv = pvs.get(l.getPvId());
            for (ResultatUeDto ue : lire(l.getDetail()).resultat().ues()) {
                UeJugee jugee = new UeJugee(ue, jurys.get(pv.getJuryId()).getSemestre(), pv, CalculNotes.EtatUe.valueOf(ue.etat()).acquise());
                jugees.merge(UeReconnues.cle(ue.code()), jugee, (avant, apres) -> avant.acquise() ? avant : apres);
            }
        });
        return jugees;
    }

    private LignePvDto lire(String detail) {
        try {
            return json.readValue(detail, LignePvDto.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
