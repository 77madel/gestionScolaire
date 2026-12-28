package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.StageService;
import com.gestionscolaire.universite.service.ReglageStageService;
import com.gestionscolaire.universite.web.StageDtos.EntrepriseDto;
import com.gestionscolaire.universite.web.StageDtos.EntrepriseSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.MotifDto;
import com.gestionscolaire.universite.web.StageDtos.ReglageStageDto;
import com.gestionscolaire.universite.web.StageDtos.SignatureDto;
import com.gestionscolaire.universite.web.StageDtos.StageDto;
import com.gestionscolaire.universite.web.StageDtos.StageSaisieDto;
import com.gestionscolaire.universite.web.StageDtos.StagesDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/** Entreprises d'accueil, conventions de stage et règles des stages et mémoires. */
@RestController
@RequestMapping("/api/universite/stages")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class StageController {

    private final StageService stages;
    private final ReglageStageService reglages;

    @GetMapping
    public StagesDto lister(@RequestParam UUID anneeId) {
        return stages.lister(anneeId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StageDto creer(@Valid @RequestBody StageSaisieDto dto) {
        return stages.creer(dto);
    }

    @PutMapping("/{id}")
    public StageDto modifier(@PathVariable UUID id, @Valid @RequestBody StageSaisieDto dto) {
        return stages.modifier(id, dto);
    }

    @PostMapping("/{id}/signature")
    public StageDto signer(@PathVariable UUID id, @Valid @RequestBody SignatureDto dto) {
        return stages.signer(id, dto);
    }

    @PostMapping("/{id}/annuler")
    public StageDto annuler(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return stages.annuler(id, dto.motif());
    }

    @PostMapping("/{id}/fichier")
    public StageDto joindre(@PathVariable UUID id, @RequestParam MultipartFile fichier) {
        return stages.joindre(id, fichier);
    }

    @GetMapping("/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return PresenceController.reponse(stages.fichier(id));
    }

    @GetMapping("/{id}/convention")
    public ResponseEntity<byte[]> convention(@PathVariable UUID id) {
        return PlanningController.reponse(stages.convention(id), false);
    }

    @PostMapping("/entreprises")
    @ResponseStatus(HttpStatus.CREATED)
    public EntrepriseDto creerEntreprise(@Valid @RequestBody EntrepriseSaisieDto dto) {
        return stages.creerEntreprise(dto);
    }

    @PutMapping("/entreprises/{id}")
    public EntrepriseDto modifierEntreprise(@PathVariable UUID id, @Valid @RequestBody EntrepriseSaisieDto dto) {
        return stages.modifierEntreprise(id, dto);
    }

    @PostMapping("/entreprises/{id}/archivage")
    public EntrepriseDto archiverEntreprise(@PathVariable UUID id, @RequestParam boolean archivee) {
        return stages.archiverEntreprise(id, archivee);
    }

    @GetMapping("/reglage")
    public ReglageStageDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/reglage")
    public ReglageStageDto regler(@Valid @RequestBody ReglageStageDto dto) {
        return reglages.regler(dto);
    }
}
