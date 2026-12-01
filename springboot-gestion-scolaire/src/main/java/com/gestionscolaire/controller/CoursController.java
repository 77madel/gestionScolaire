package com.gestionscolaire.controller;

import com.gestionscolaire.dto.CoursDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Cours;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.MatiereRepository;
import com.gestionscolaire.service.CoursService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** CRUD administration/enseignant (un enseignant ne gère que ses propres cours - cf. SecurityService.verifierProprietaireCours). */
@RestController
@RequestMapping("/api/cours")
@RequiredArgsConstructor
public class CoursController {

    private final CoursService coursService;
    private final MatiereRepository matiereRepository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;

    @GetMapping("/{id}")
    public CoursDto findById(@PathVariable UUID id) {
        return toDto(coursService.findById(id));
    }

    @GetMapping("/enseignant/{enseignantId}")
    public List<CoursDto> findByEnseignant(@PathVariable UUID enseignantId) {
        return coursService.findByEnseignant(enseignantId).stream().map(this::toDto).toList();
    }

    @PostMapping
    public ResponseEntity<CoursDto> create(@RequestBody CoursDto dto) {
        Cours cree = coursService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public CoursDto update(@PathVariable UUID id, @RequestBody CoursDto dto) {
        return toDto(coursService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        coursService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Cours toEntity(CoursDto dto) {
        Cours c = new Cours();
        c.setId(dto.id());
        c.setTitre(dto.titre());
        c.setDescription(dto.description());
        c.setMatiere(matiereRepository.findById(dto.matiereId())
                .orElseThrow(() -> new ResourceNotFoundException("Matière", dto.matiereId())));
        c.setClasse(classeRepository.findById(dto.classeId())
                .orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId())));
        c.setEnseignant(enseignantRepository.findById(dto.enseignantId())
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", dto.enseignantId())));
        c.setAnneeScolaire(anneeScolaireRepository.findById(dto.anneeScolaireId())
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId())));
        c.setActif(dto.actif());
        return c;
    }

    private CoursDto toDto(Cours c) {
        return new CoursDto(c.getId(), c.getTitre(), c.getDescription(), c.getMatiere().getId(), c.getClasse().getId(),
                c.getEnseignant().getId(), c.getAnneeScolaire().getId(), c.getDateCreation(), c.isActif());
    }
}
