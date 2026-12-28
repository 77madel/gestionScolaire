package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.EnqueteService;
import com.gestionscolaire.universite.web.EnqueteDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Avis anonymes des étudiants sur leurs cours (EF-ENS-09). */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class EnqueteController {

    private final EnqueteService enquetes;

    @GetMapping("/enquetes")
    public List<EnqueteDto> lister(@RequestParam UUID annee) {
        return enquetes.lister(annee);
    }

    @PostMapping("/enquetes")
    @ResponseStatus(HttpStatus.CREATED)
    public EnqueteDto creer(@Valid @RequestBody EnqueteSaisieDto dto) {
        return enquetes.creer(dto);
    }

    @GetMapping("/enquetes/{id}")
    public ResultatsDto resultats(@PathVariable UUID id) {
        return enquetes.resultats(id);
    }

    @PutMapping("/enquetes/{id}/fin")
    public EnqueteDto changerFin(@PathVariable UUID id, @Valid @RequestBody FinEnqueteDto dto) {
        return enquetes.changerFin(id, dto.fin());
    }

    @PostMapping("/enquetes/{id}/arreter")
    public EnqueteDto arreter(@PathVariable UUID id) {
        return enquetes.arreter(id);
    }

    @DeleteMapping("/enquetes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        enquetes.supprimer(id);
    }

    @DeleteMapping("/enquetes/commentaires/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerCommentaire(@PathVariable UUID id) {
        enquetes.retirerCommentaire(id);
    }

    @GetMapping("/enquetes/reglage")
    public ReglageEnqueteDto reglage() {
        return enquetes.reglage();
    }

    @PutMapping("/enquetes/reglage")
    public ReglageEnqueteDto regler(@Valid @RequestBody ReglageEnqueteDto dto) {
        return enquetes.regler(dto);
    }

    // --- Enseignant ---

    @GetMapping("/avis-recus")
    public List<ResultatsDto> recus() {
        return enquetes.lesMiens();
    }

    // --- Étudiant ---

    @GetMapping("/mes-avis")
    public List<MonEnqueteDto> aRemplir() {
        return enquetes.aRemplir();
    }

    @PostMapping("/mes-avis/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void repondre(@PathVariable UUID id, @Valid @RequestBody AvisDto dto) {
        enquetes.repondre(id, dto);
    }
}
