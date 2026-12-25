package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.DepartService;
import com.gestionscolaire.universite.web.DepartDtos.DepartDto;
import com.gestionscolaire.universite.web.DepartDtos.DepartSaisieDto;
import com.gestionscolaire.universite.web.DepartDtos.EtudiantTrouveDto;
import com.gestionscolaire.universite.web.DepartDtos.RetourDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Sorties, suspensions et réintégrations des étudiants. */
@RestController
@RequestMapping("/api/universite/departs")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class DepartController {

    private final DepartService service;

    @GetMapping
    public List<DepartDto> departs() {
        return service.lister();
    }

    @GetMapping("/etudiant")
    public EtudiantTrouveDto etudiant(@RequestParam String matricule) {
        return service.chercher(matricule);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartDto enregistrer(@Valid @RequestBody DepartSaisieDto dto) {
        return service.enregistrer(dto);
    }

    @PostMapping("/{id}/retour")
    public DepartDto reintegrer(@PathVariable UUID id, @Valid @RequestBody RetourDto dto) {
        return service.reintegrer(id, dto);
    }
}
