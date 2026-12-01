package com.gestionscolaire.controller;

import com.gestionscolaire.dto.CreneauEdtDto;
import com.gestionscolaire.dto.ParametresGenerationEdtDto;
import com.gestionscolaire.dto.ResultatGenerationEdtDto;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.service.CreneauEdtService;
import com.gestionscolaire.service.ResultatGenerationEdt;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * La création/modification passe systématiquement par CreneauEdtService, qui
 * refuse toute opération créant un conflit enseignant/salle/classe - cf. EDT-02.
 * En cas de conflit, l'API renvoie 409 (RegleGestionException).
 */
@RestController
@RequestMapping("/api/creneaux-edt")
@RequiredArgsConstructor
public class CreneauEdtController {

    private final CreneauEdtService creneauEdtService;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;

    @GetMapping("/{id}")
    public CreneauEdtDto findById(@PathVariable UUID id) {
        return toDto(creneauEdtService.findById(id));
    }

    @GetMapping("/classe/{classeId}")
    public List<CreneauEdtDto> emploiDuTempsClasse(@PathVariable UUID classeId, @RequestParam UUID anneeScolaireId) {
        return creneauEdtService.findEmploiDuTempsClasse(classeId, anneeScolaireId).stream().map(this::toDto).toList();
    }

    @GetMapping("/enseignant/{enseignantId}")
    public List<CreneauEdtDto> emploiDuTempsEnseignant(@PathVariable UUID enseignantId, @RequestParam UUID anneeScolaireId) {
        return creneauEdtService.findEmploiDuTempsEnseignant(enseignantId, anneeScolaireId).stream().map(this::toDto).toList();
    }

    /** "Mes cours du jour" d'un enseignant, pour lui permettre de faire l'appel - cf. ABS-01. */
    @GetMapping("/enseignant/{enseignantId}/aujourdhui")
    public List<CreneauEdtDto> emploiDuJourEnseignant(@PathVariable UUID enseignantId, @RequestParam UUID anneeScolaireId) {
        return creneauEdtService.findCreneauxDuJourEnseignant(enseignantId, anneeScolaireId).stream().map(this::toDto).toList();
    }

    /** Consultation de l'emploi du temps par salle - cf. EDT-05. */
    @GetMapping("/salle/{salleId}")
    public List<CreneauEdtDto> emploiDuTempsSalle(@PathVariable UUID salleId, @RequestParam UUID anneeScolaireId) {
        return creneauEdtService.findEmploiDuTempsSalle(salleId, anneeScolaireId).stream().map(this::toDto).toList();
    }

    /**
     * Génère automatiquement l'emploi du temps hebdomadaire d'une classe - cf. EDT-01.
     * N'écrase jamais les créneaux existants ; renvoie les créneaux créés et d'éventuels
     * avertissements (matière sans enseignant affecté, créneaux insuffisants, etc).
     */
    @PostMapping("/generer")
    public ResultatGenerationEdtDto generer(@RequestParam UUID classeId, @RequestParam UUID anneeScolaireId,
                                             @Valid @RequestBody ParametresGenerationEdtDto parametres) {
        ResultatGenerationEdt resultat = creneauEdtService.genererPourClasse(classeId, anneeScolaireId, parametres);
        return new ResultatGenerationEdtDto(
                resultat.creneauxCrees().stream().map(this::toDto).toList(),
                resultat.avertissements());
    }

    @PostMapping
    public ResponseEntity<CreneauEdtDto> create(@Valid @RequestBody CreneauEdtDto dto) {
        CreneauEdt cree = creneauEdtService.creer(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public CreneauEdtDto update(@PathVariable UUID id, @Valid @RequestBody CreneauEdtDto dto) {
        return toDto(creneauEdtService.modifier(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        creneauEdtService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private CreneauEdt toEntity(CreneauEdtDto dto) {
        CreneauEdt c = new CreneauEdt();
        c.setId(dto.id());
        classeRepository.findById(dto.classeId()).ifPresent(c::setClasse);
        matiereRepository.findById(dto.matiereId()).ifPresent(c::setMatiere);
        enseignantRepository.findById(dto.enseignantId()).ifPresent(c::setEnseignant);
        salleRepository.findById(dto.salleId()).ifPresent(c::setSalle);
        anneeScolaireRepository.findById(dto.anneeScolaireId()).ifPresent(c::setAnneeScolaire);
        c.setJourSemaine(dto.jourSemaine());
        c.setHeureDebut(dto.heureDebut());
        c.setHeureFin(dto.heureFin());
        return c;
    }

    private CreneauEdtDto toDto(CreneauEdt c) {
        return new CreneauEdtDto(c.getId(), c.getClasse().getId(), c.getMatiere().getId(),
                c.getEnseignant().getId(), c.getSalle().getId(), c.getAnneeScolaire().getId(),
                c.getJourSemaine(), c.getHeureDebut(), c.getHeureFin());
    }
}
