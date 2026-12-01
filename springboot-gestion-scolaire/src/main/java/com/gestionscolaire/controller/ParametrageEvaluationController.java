package com.gestionscolaire.controller;

import com.gestionscolaire.dto.ParametrageEvaluationDto;
import com.gestionscolaire.model.ParametrageEvaluation;
import com.gestionscolaire.repository.MatiereRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.service.ParametrageEvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Barème/coefficient par défaut d'un type d'évaluation, paramétrés par niveau/matière - cf. NOT-02. */
@RestController
@RequestMapping("/api/parametrage-evaluation")
@RequiredArgsConstructor
public class ParametrageEvaluationController {

    private final ParametrageEvaluationService parametrageEvaluationService;
    private final NiveauRepository niveauRepository;
    private final MatiereRepository matiereRepository;

    @GetMapping
    public List<ParametrageEvaluationDto> findByNiveauEtMatiere(@RequestParam UUID niveauId, @RequestParam UUID matiereId) {
        return parametrageEvaluationService.findByNiveauEtMatiere(niveauId, matiereId).stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public ParametrageEvaluationDto findById(@PathVariable UUID id) {
        return toDto(parametrageEvaluationService.findById(id));
    }

    @PostMapping
    public ResponseEntity<ParametrageEvaluationDto> create(@Valid @RequestBody ParametrageEvaluationDto dto) {
        ParametrageEvaluation cree = parametrageEvaluationService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public ParametrageEvaluationDto update(@PathVariable UUID id, @Valid @RequestBody ParametrageEvaluationDto dto) {
        return toDto(parametrageEvaluationService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        parametrageEvaluationService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private ParametrageEvaluation toEntity(ParametrageEvaluationDto dto) {
        ParametrageEvaluation p = new ParametrageEvaluation();
        p.setId(dto.id());
        niveauRepository.findById(dto.niveauId()).ifPresent(p::setNiveau);
        matiereRepository.findById(dto.matiereId()).ifPresent(p::setMatiere);
        p.setTypeEvaluation(dto.typeEvaluation());
        p.setBareme(dto.bareme() != null ? dto.bareme() : new BigDecimal("20.00"));
        p.setCoefficient(dto.coefficient() != null ? dto.coefficient() : BigDecimal.ONE);
        return p;
    }

    private ParametrageEvaluationDto toDto(ParametrageEvaluation p) {
        return new ParametrageEvaluationDto(p.getId(), p.getNiveau().getId(), p.getMatiere().getId(),
                p.getTypeEvaluation(), p.getBareme(), p.getCoefficient());
    }
}
