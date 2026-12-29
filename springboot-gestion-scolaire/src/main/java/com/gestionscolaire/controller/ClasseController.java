package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.ClasseDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.FiliereRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.service.ClasseService;
import jakarta.validation.Valid;
import com.gestionscolaire.model.enums.Vacation;
import com.gestionscolaire.repository.SalleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/classes")
@RequiredArgsConstructor
public class ClasseController {

    private final ClasseService classeService;
    private final NiveauRepository niveauRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final EnseignantRepository enseignantRepository;
    private final FiliereRepository filiereRepository;
    private final SalleRepository salleRepository;

    @GetMapping
    public Page<ClasseDto> findByAnneeScolaire(@RequestParam UUID anneeScolaireId,
                                                @RequestParam(required = false) UUID niveauId,
                                                @PageableDefault(size = 20) Pageable pageable) {
        if (niveauId != null) {
            return new org.springframework.data.domain.PageImpl<>(
                    classeService.findByNiveauEtAnnee(niveauId, anneeScolaireId).stream().map(this::toDto).toList());
        }
        return classeService.findByAnneeScolaire(anneeScolaireId, pageable).map(this::toDto);
    }

    @GetMapping("/{id}")
    public ClasseDto findById(@PathVariable UUID id) {
        return toDto(classeService.findById(id));
    }

    @GetMapping("/{id}/peut-accueillir")
    public boolean peutAccueillir(@PathVariable UUID id, @RequestParam(defaultValue = "1") int nombre) {
        return classeService.peutAccueillirElevesSupplementaires(id, nombre);
    }

    @PostMapping
    public ResponseEntity<ClasseDto> create(@Valid @RequestBody ClasseDto dto) {
        Classe creee = classeService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(creee));
    }

    @PutMapping("/{id}")
    public ClasseDto update(@PathVariable UUID id, @Valid @RequestBody ClasseDto dto) {
        return toDto(classeService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        classeService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Classe toEntity(ClasseDto dto) {
        Classe c = new Classe();
        c.setId(dto.id());
        c.setNiveau(niveauRepository.findById(dto.niveauId())
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId())));
        c.setAnneeScolaire(anneeScolaireRepository.findById(dto.anneeScolaireId())
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId())));
        c.setNom(dto.nom());
        c.setEffectifMax(dto.effectifMax());
        if (dto.professeurPrincipalId() != null) {
            enseignantRepository.findById(dto.professeurPrincipalId()).ifPresent(c::setProfesseurPrincipal);
        }
        c.setFiliere(dto.filiereId() != null ? filiereRepository.findById(dto.filiereId()).orElse(null) : null);
        c.setVacation(dto.vacation() == null ? Vacation.JOURNEE : dto.vacation());
        c.setSalle(dto.salleId() == null ? null : salleRepository.findById(dto.salleId()).orElseThrow(() -> new ResourceNotFoundException("Salle", dto.salleId())));
        return c;
    }

    private ClasseDto toDto(Classe c) {
        return new ClasseDto(c.getId(), c.getNiveau().getId(), c.getAnneeScolaire().getId(), c.getNom(),
                c.getEffectifMax(), c.getProfesseurPrincipal() != null ? c.getProfesseurPrincipal().getId() : null,
                c.getFiliere() != null ? c.getFiliere().getId() : null, c.getVacation(), c.getSalle() != null ? c.getSalle().getId() : null);
    }
}
