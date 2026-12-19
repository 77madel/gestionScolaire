package com.gestionscolaire.controller;

import com.gestionscolaire.dto.CandidatExamenDto;
import com.gestionscolaire.dto.SaisieResultatExamenDto;
import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.service.ExamenNationalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Examens nationaux. Les routes du DEF n'existent (404) que si le profil active EXAMEN_DEF,
 * celles du BAC que s'il active EXAMEN_BAC.
 */
@RestController
@RequestMapping("/api/examens")
@RequiredArgsConstructor
public class ExamenNationalController {

    private final ExamenNationalService examenNationalService;

    @ModuleRequis(Module.EXAMEN_DEF)
    @GetMapping("/def/candidats")
    public List<CandidatExamenDto> candidatsDef(@RequestParam UUID anneeScolaireId) {
        return examenNationalService.candidats(ExamenNational.DEF, anneeScolaireId);
    }

    @ModuleRequis(Module.EXAMEN_DEF)
    @PutMapping("/def/resultats")
    public CandidatExamenDto saisirDef(@Valid @RequestBody SaisieResultatExamenDto dto) {
        return examenNationalService.saisirResultat(ExamenNational.DEF, dto.eleveId(), dto.anneeScolaireId(), dto.resultat());
    }

    @ModuleRequis(Module.EXAMEN_BAC)
    @GetMapping("/bac/candidats")
    public List<CandidatExamenDto> candidatsBac(@RequestParam UUID anneeScolaireId) {
        return examenNationalService.candidats(ExamenNational.BAC, anneeScolaireId);
    }

    @ModuleRequis(Module.EXAMEN_BAC)
    @PutMapping("/bac/resultats")
    public CandidatExamenDto saisirBac(@Valid @RequestBody SaisieResultatExamenDto dto) {
        return examenNationalService.saisirResultat(ExamenNational.BAC, dto.eleveId(), dto.anneeScolaireId(), dto.resultat());
    }
}
