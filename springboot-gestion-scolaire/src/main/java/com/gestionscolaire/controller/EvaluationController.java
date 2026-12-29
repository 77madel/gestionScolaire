package com.gestionscolaire.controller;

import com.gestionscolaire.dto.EvaluationDto;
import com.gestionscolaire.model.Evaluation;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.service.EvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/evaluations")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;
    private final MatiereRepository matiereRepository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final PeriodeRepository periodeRepository;

    @GetMapping
    public List<EvaluationDto> findByClasseEtPeriode(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return evaluationService.findByClasseEtPeriode(classeId, periodeId).stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public EvaluationDto findById(@PathVariable UUID id) {
        return toDto(evaluationService.findById(id));
    }

    @PostMapping
    public ResponseEntity<EvaluationDto> create(@Valid @RequestBody EvaluationDto dto) {
        Evaluation cree = evaluationService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public EvaluationDto update(@PathVariable UUID id, @Valid @RequestBody EvaluationDto dto) {
        return toDto(evaluationService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        evaluationService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Dérogation exceptionnelle de date limite de saisie pour cette évaluation précise, réservée
     * à la direction (cf. SecurityConfig) et tracée dans le journal d'audit - cf. NOT-05.
     */
    @PostMapping("/{id}/deroger")
    public EvaluationDto accorderDerogation(@PathVariable UUID id,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate nouvelleDateLimite,
                                             @RequestParam UUID utilisateurId,
                                             @RequestParam(required = false) String motif) {
        return toDto(evaluationService.accorderDerogation(id, nouvelleDateLimite, utilisateurId, motif));
    }

    private Evaluation toEntity(EvaluationDto dto) {
        Evaluation e = new Evaluation();
        e.setId(dto.id());
        matiereRepository.findById(dto.matiereId()).ifPresent(e::setMatiere);
        classeRepository.findById(dto.classeId()).ifPresent(e::setClasse);
        enseignantRepository.findById(dto.enseignantId()).ifPresent(e::setEnseignant);
        periodeRepository.findById(dto.periodeId()).ifPresent(e::setPeriode);
        e.setTypeEvaluation(dto.typeEvaluation());
        e.setLibelle(dto.libelle() == null || dto.libelle().isBlank() ? null : dto.libelle().trim());
        e.setDate(dto.date());
        e.setBareme(dto.bareme() != null ? dto.bareme() : new BigDecimal("20.00"));
        e.setCoefficient(dto.coefficient() != null ? dto.coefficient() : BigDecimal.ONE);
        // dateLimiteDerogation n'est JAMAIS repris du DTO ici : seul accorderDerogation() (réservé à la
        // direction) peut la modifier - sinon un enseignant pourrait se l'auto-accorder via un simple PUT - cf. NOT-05.
        return e;
    }

    private EvaluationDto toDto(Evaluation e) {
        return new EvaluationDto(e.getId(), e.getMatiere().getId(), e.getClasse().getId(),
                e.getEnseignant().getId(), e.getPeriode().getId(), e.getTypeEvaluation(), e.getDate(),
                e.getBareme(), e.getCoefficient(), e.getDateLimiteDerogation(), e.getLibelle());
    }
}
