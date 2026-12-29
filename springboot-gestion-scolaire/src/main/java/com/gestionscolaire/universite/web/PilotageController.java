package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.DomaineStatistique;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.StatistiqueService;
import com.gestionscolaire.universite.web.StatistiqueDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tableaux de bord et états statistiques (EF-PIL-01 à 08). */
@RestController
@RequestMapping("/api/universite/statistiques")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class PilotageController {

    private final StatistiqueService statistiques;

    @GetMapping("/domaines/{domaine}")
    public StatistiqueDto domaine(@PathVariable DomaineStatistique domaine, @RequestParam UUID annee,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return statistiques.domaine(domaine, annee, du, au);
    }

    @GetMapping("/domaines/{domaine}/export")
    public ResponseEntity<byte[]> exporter(@PathVariable DomaineStatistique domaine, @RequestParam UUID annee, @RequestParam(defaultValue = "false") boolean classeur,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return reponse(statistiques.exporter(domaine, annee, du, au, classeur), classeur);
    }

    @GetMapping("/reglage")
    public ReglageStatistiqueDto reglage() {
        return statistiques.reglage();
    }

    @PutMapping("/reglage")
    public ReglageStatistiqueDto regler(@Valid @RequestBody ReglageStatistiqueDto dto) {
        return statistiques.regler(dto);
    }

    // --- États de la tutelle ---

    @GetMapping("/axes")
    public List<AxeDto> axes() {
        return statistiques.axes();
    }

    @GetMapping("/etats")
    public List<ModeleEtatDto> etats() {
        return statistiques.etats();
    }

    @PostMapping("/etats")
    @ResponseStatus(HttpStatus.CREATED)
    public ModeleEtatDto creer(@Valid @RequestBody ModeleEtatDto dto) {
        return statistiques.enregistrer(null, dto);
    }

    @PutMapping("/etats/{id}")
    public ModeleEtatDto modifier(@PathVariable UUID id, @Valid @RequestBody ModeleEtatDto dto) {
        return statistiques.enregistrer(id, dto);
    }

    @DeleteMapping("/etats/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        statistiques.supprimer(id);
    }

    @GetMapping("/etats/{id}")
    public StatistiqueDto etat(@PathVariable UUID id, @RequestParam UUID annee) {
        return statistiques.etat(id, annee);
    }

    @GetMapping("/etats/{id}/export")
    public ResponseEntity<byte[]> exporterEtat(@PathVariable UUID id, @RequestParam UUID annee, @RequestParam(defaultValue = "false") boolean classeur) {
        return reponse(statistiques.exporterEtat(id, annee, classeur), classeur);
    }

    private static ResponseEntity<byte[]> reponse(PlanningService.Document document, boolean classeur) {
        return Telechargement.reponse(document.nom(), classeur ? Telechargement.EXCEL : MediaType.APPLICATION_PDF, document.contenu());
    }
}
