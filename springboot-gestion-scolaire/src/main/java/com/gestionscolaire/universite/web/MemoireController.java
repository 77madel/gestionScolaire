package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.MemoireService;
import com.gestionscolaire.universite.service.SoutenanceService;
import com.gestionscolaire.universite.web.StageDtos.AutorisationDto;
import com.gestionscolaire.universite.web.StageDtos.AvisMemoireSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.ChoixMemoireDto;
import com.gestionscolaire.universite.web.StageDtos.DecisionThemeDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDetailDto;
import com.gestionscolaire.universite.web.StageDtos.MemoireDto;
import com.gestionscolaire.universite.web.StageDtos.MotifDto;
import com.gestionscolaire.universite.web.StageDtos.NoteSoutenanceDto;
import com.gestionscolaire.universite.web.StageDtos.RendezVousSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.SoutenanceSaisieDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Mémoires, vus par les services, les directeurs et les jurys. */
@RestController
@RequestMapping("/api/universite/memoires")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MemoireController {

    private final MemoireService memoires;
    private final SoutenanceService soutenances;

    @GetMapping
    public List<MemoireDto> lister(@RequestParam(required = false) UUID anneeId) {
        return memoires.lister(anneeId);
    }

    @GetMapping("/{id}")
    public MemoireDetailDto detail(@PathVariable UUID id) {
        return memoires.detail(id);
    }

    @GetMapping("/{id}/choix")
    public ChoixMemoireDto choix(@PathVariable UUID id) {
        return memoires.choix(id);
    }

    @PostMapping("/{id}/decision")
    public MemoireDetailDto decider(@PathVariable UUID id, @Valid @RequestBody DecisionThemeDto dto) {
        return memoires.decider(id, dto);
    }

    @PostMapping("/{id}/rendez-vous")
    public MemoireDetailDto noterRendezVous(@PathVariable UUID id, @Valid @RequestBody RendezVousSaisieDto dto) {
        return memoires.noterRendezVous(id, dto);
    }

    @PostMapping("/{id}/avis")
    public MemoireDetailDto donnerAvis(@PathVariable UUID id, @Valid @RequestBody AvisMemoireSaisieDto dto) {
        return memoires.donnerAvis(id, dto);
    }

    @PostMapping("/{id}/autorisation")
    public MemoireDetailDto autoriser(@PathVariable UUID id, @Valid @RequestBody AutorisationDto dto) {
        return memoires.autoriser(id, dto.derogation());
    }

    @PostMapping("/{id}/autorisation/retrait")
    public MemoireDetailDto retirerAutorisation(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return soutenances.retirerAutorisation(id, dto.motif());
    }

    @PutMapping("/{id}/soutenance")
    public MemoireDetailDto planifier(@PathVariable UUID id, @Valid @RequestBody SoutenanceSaisieDto dto) {
        return soutenances.planifier(id, dto);
    }

    @PostMapping("/{id}/note")
    public MemoireDetailDto noter(@PathVariable UUID id, @Valid @RequestBody NoteSoutenanceDto dto) {
        return soutenances.noter(id, dto);
    }

    @GetMapping("/{id}/pv")
    public ResponseEntity<byte[]> procesVerbal(@PathVariable UUID id) {
        return PlanningController.reponse(soutenances.procesVerbal(id), false);
    }

    @PostMapping("/{id}/transmission")
    public MemoireDetailDto transmettre(@PathVariable UUID id) {
        return memoires.transmettre(id);
    }

    @GetMapping("/{id}/versions/{versionId}")
    public ResponseEntity<byte[]> version(@PathVariable UUID id, @PathVariable UUID versionId) {
        return PresenceController.reponse(memoires.version(id, versionId));
    }
}
