package com.gestionscolaire.controller;

import com.gestionscolaire.dto.AffectationEnseignantDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.MatiereRepository;
import com.gestionscolaire.service.AffectationEnseignantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/affectations-enseignants")
@RequiredArgsConstructor
public class AffectationEnseignantController {

    private final AffectationEnseignantService affectationEnseignantService;
    private final EnseignantRepository enseignantRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;

    @GetMapping("/{id}")
    public AffectationEnseignantDto findById(@PathVariable UUID id) {
        return toDto(affectationEnseignantService.findById(id));
    }

    @GetMapping("/enseignant/{enseignantId}")
    public List<AffectationEnseignantDto> findByEnseignant(@PathVariable UUID enseignantId,
                                                             @RequestParam UUID anneeScolaireId) {
        return affectationEnseignantService.findByEnseignant(enseignantId, anneeScolaireId)
                .stream().map(this::toDto).toList();
    }

    @GetMapping("/classe/{classeId}")
    public List<AffectationEnseignantDto> findByClasse(@PathVariable UUID classeId,
                                                         @RequestParam UUID anneeScolaireId) {
        return affectationEnseignantService.findByClasse(classeId, anneeScolaireId)
                .stream().map(this::toDto).toList();
    }

    /** La charge horaire de l'enseignant est automatiquement contrôlée si une limite est renseignée sur sa fiche (cf. CLS-06). */
    @PostMapping
    public ResponseEntity<AffectationEnseignantDto> affecter(@Valid @RequestBody AffectationEnseignantDto dto) {
        AffectationEnseignant creee = affectationEnseignantService.affecter(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(creee));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        affectationEnseignantService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private AffectationEnseignant toEntity(AffectationEnseignantDto dto) {
        AffectationEnseignant a = new AffectationEnseignant();
        a.setId(dto.id());
        a.setEnseignant(enseignantRepository.findById(dto.enseignantId())
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", dto.enseignantId())));
        a.setClasse(classeRepository.findById(dto.classeId())
                .orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId())));
        a.setMatiere(matiereRepository.findById(dto.matiereId())
                .orElseThrow(() -> new ResourceNotFoundException("Matière", dto.matiereId())));
        a.setAnneeScolaire(anneeScolaireRepository.findById(dto.anneeScolaireId())
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId())));
        a.setVolumeHoraire(dto.volumeHoraire());
        return a;
    }

    private AffectationEnseignantDto toDto(AffectationEnseignant a) {
        return new AffectationEnseignantDto(a.getId(), a.getEnseignant().getId(), a.getClasse().getId(),
                a.getMatiere().getId(), a.getAnneeScolaire().getId(), a.getVolumeHoraire(), a.getCodeRegroupement());
    }
}
