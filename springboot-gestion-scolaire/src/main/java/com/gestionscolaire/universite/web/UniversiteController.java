package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.MaquetteService;
import com.gestionscolaire.universite.service.StructureService;
import com.gestionscolaire.universite.service.TableauBordUniversiteService;
import com.gestionscolaire.universite.web.EvaluationDtos.DecisionReglesDto;
import com.gestionscolaire.universite.web.UniversiteDto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Espace université : répond 404 pour tout établissement dont le profil n'est pas « Université ».
 * Les droits par rôle sont déclarés dans SecurityConfig.
 */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class UniversiteController {

    private final StructureService structureService;
    private final MaquetteService maquetteService;
    private final TableauBordUniversiteService tableauBordService;

    @GetMapping("/tableau-de-bord")
    public TableauBordDto tableauBord() {
        return tableauBordService.tableauBord();
    }

    // --- Structure ---

    @GetMapping("/unites")
    public List<UniteDto> unites() {
        return structureService.unitesVisibles();
    }

    @PostMapping("/unites")
    @ResponseStatus(HttpStatus.CREATED)
    public UniteDto creerUnite(@Valid @RequestBody UniteDto dto) {
        return structureService.creerUnite(dto);
    }

    @PutMapping("/unites/{id}")
    public UniteDto modifierUnite(@PathVariable UUID id, @Valid @RequestBody UniteDto dto) {
        return structureService.modifierUnite(id, dto);
    }

    @PostMapping("/unites/{id}/archiver")
    public UniteDto archiverUnite(@PathVariable UUID id) {
        return structureService.archiverUnite(id, true);
    }

    @PostMapping("/unites/{id}/reactiver")
    public UniteDto reactiverUnite(@PathVariable UUID id) {
        return structureService.archiverUnite(id, false);
    }

    @DeleteMapping("/unites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerUnite(@PathVariable UUID id) {
        structureService.supprimerUnite(id);
    }

    @GetMapping("/formations")
    public List<FormationDto> formations() {
        return structureService.formationsVisibles();
    }

    @PostMapping("/formations")
    @ResponseStatus(HttpStatus.CREATED)
    public FormationDto creerFormation(@Valid @RequestBody FormationDto dto) {
        return structureService.creerFormation(dto);
    }

    @PutMapping("/formations/{id}")
    public FormationDto modifierFormation(@PathVariable UUID id, @Valid @RequestBody FormationDto dto) {
        return structureService.modifierFormation(id, dto);
    }

    @PostMapping("/formations/{id}/archiver")
    public FormationDto archiverFormation(@PathVariable UUID id) {
        return structureService.archiverFormation(id, true);
    }

    @PostMapping("/formations/{id}/reactiver")
    public FormationDto reactiverFormation(@PathVariable UUID id) {
        return structureService.archiverFormation(id, false);
    }

    @DeleteMapping("/formations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerFormation(@PathVariable UUID id) {
        structureService.supprimerFormation(id);
    }

    // --- Maquettes ---

    @GetMapping("/maquettes")
    public List<MaquetteResumeDto> maquettes() {
        return maquetteService.lister();
    }

    @GetMapping("/maquettes/{id}")
    public MaquetteDto maquette(@PathVariable UUID id) {
        return maquetteService.detail(id);
    }

    @PostMapping("/maquettes")
    @ResponseStatus(HttpStatus.CREATED)
    public MaquetteDto creerMaquette(@Valid @RequestBody NouvelleMaquetteDto dto) {
        return maquetteService.creer(dto.formationId(), dto.promotion());
    }

    @PostMapping("/maquettes/{id}/dupliquer")
    @ResponseStatus(HttpStatus.CREATED)
    public MaquetteDto dupliquer(@PathVariable UUID id, @Valid @RequestBody DuplicationDto dto) {
        return maquetteService.dupliquer(id, dto.promotion());
    }

    @PutMapping("/maquettes/{id}/regles")
    public MaquetteDto modifierRegles(@PathVariable UUID id, @Valid @RequestBody ReglesDto dto) {
        return maquetteService.modifierRegles(id, dto);
    }

    @DeleteMapping("/maquettes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerMaquette(@PathVariable UUID id) {
        maquetteService.supprimer(id);
    }

    @PostMapping("/maquettes/{id}/regles")
    public MaquetteDto deciderRegles(@PathVariable UUID id, @Valid @RequestBody DecisionReglesDto dto) {
        return maquetteService.deciderRegles(id, dto);
    }

    @PostMapping("/maquettes/{id}/soumettre")
    public MaquetteDto soumettre(@PathVariable UUID id) {
        return maquetteService.soumettre(id);
    }

    @PostMapping("/maquettes/{id}/valider")
    public MaquetteDto valider(@PathVariable UUID id) {
        return maquetteService.valider(id);
    }

    @PostMapping("/maquettes/{id}/retourner")
    public MaquetteDto retourner(@PathVariable UUID id, @Valid @RequestBody RetourDto dto) {
        return maquetteService.retourner(id, dto.motif());
    }

    @PostMapping("/maquettes/{id}/archiver")
    public MaquetteDto archiverMaquette(@PathVariable UUID id) {
        return maquetteService.archiver(id);
    }

    @PostMapping("/maquettes/{id}/ue")
    @ResponseStatus(HttpStatus.CREATED)
    public MaquetteDto ajouterUe(@PathVariable UUID id, @Valid @RequestBody UeDto dto) {
        return maquetteService.ajouterUe(id, dto);
    }

    @PutMapping("/maquettes/ue/{ueId}")
    public MaquetteDto modifierUe(@PathVariable UUID ueId, @Valid @RequestBody UeDto dto) {
        return maquetteService.modifierUe(ueId, dto);
    }

    @DeleteMapping("/maquettes/ue/{ueId}")
    public MaquetteDto supprimerUe(@PathVariable UUID ueId) {
        return maquetteService.supprimerUe(ueId);
    }

    @PostMapping("/maquettes/ue/{ueId}/ec")
    @ResponseStatus(HttpStatus.CREATED)
    public MaquetteDto ajouterEc(@PathVariable UUID ueId, @Valid @RequestBody EcDto dto) {
        return maquetteService.ajouterEc(ueId, dto);
    }

    @PutMapping("/maquettes/ec/{ecId}")
    public MaquetteDto modifierEc(@PathVariable UUID ecId, @Valid @RequestBody EcDto dto) {
        return maquetteService.modifierEc(ecId, dto);
    }

    @DeleteMapping("/maquettes/ec/{ecId}")
    public MaquetteDto supprimerEc(@PathVariable UUID ecId) {
        return maquetteService.supprimerEc(ecId);
    }
}
