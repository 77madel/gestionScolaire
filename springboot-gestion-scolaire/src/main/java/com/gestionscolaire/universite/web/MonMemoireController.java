package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.MemoireService;
import com.gestionscolaire.universite.service.StageService;
import com.gestionscolaire.universite.web.StageDtos.AccordDto;
import com.gestionscolaire.universite.web.StageDtos.MonMemoireDto;
import com.gestionscolaire.universite.web.StageDtos.ThemeSaisieDto;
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

/** Stage et mémoire de l'étudiant connecté. */
@RestController
@RequestMapping("/api/universite/mon-memoire")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MonMemoireController {

    private final MemoireService memoires;
    private final StageService stages;

    @GetMapping
    public MonMemoireDto lire() {
        return memoires.mien();
    }

    @PutMapping("/theme")
    public MonMemoireDto proposer(@Valid @RequestBody ThemeSaisieDto dto) {
        return memoires.proposer(dto);
    }

    @PostMapping("/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public MonMemoireDto deposer(@RequestParam MultipartFile fichier, @RequestParam(required = false) String commentaire) {
        return memoires.deposer(fichier, commentaire);
    }

    @GetMapping("/versions/{id}")
    public ResponseEntity<byte[]> version(@PathVariable UUID id) {
        return PresenceController.reponse(memoires.maVersion(id));
    }

    @PostMapping("/accord")
    public MonMemoireDto accorder(@Valid @RequestBody AccordDto dto) {
        return memoires.accorder(dto.diffusion());
    }

    @GetMapping("/stages/{id}/convention")
    public ResponseEntity<byte[]> convention(@PathVariable UUID id) {
        return PlanningController.reponse(stages.maConvention(id), false);
    }

    @GetMapping("/stages/{id}/fichier")
    public ResponseEntity<byte[]> conventionSignee(@PathVariable UUID id) {
        return PresenceController.reponse(stages.monFichier(id));
    }
}
