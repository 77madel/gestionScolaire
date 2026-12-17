package com.gestionscolaire.controller;

import com.gestionscolaire.dto.MatiereNiveauDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.MatiereNiveau;
import com.gestionscolaire.repository.FiliereRepository;
import com.gestionscolaire.repository.MatiereRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.service.MatiereNiveauService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/matiere-niveau")
@RequiredArgsConstructor
public class MatiereNiveauController {

    private final MatiereNiveauService matiereNiveauService;
    private final MatiereRepository matiereRepository;
    private final NiveauRepository niveauRepository;
    private final FiliereRepository filiereRepository;

    @GetMapping("/niveau/{niveauId}")
    public List<MatiereNiveauDto> findByNiveau(@PathVariable UUID niveauId) {
        return matiereNiveauService.findByNiveau(niveauId).stream().map(this::toDto).toList();
    }

    @GetMapping("/matiere/{matiereId}")
    public List<MatiereNiveauDto> findByMatiere(@PathVariable UUID matiereId) {
        return matiereNiveauService.findByMatiere(matiereId).stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public MatiereNiveauDto findById(@PathVariable UUID id) {
        return toDto(matiereNiveauService.findById(id));
    }

    @PostMapping
    public ResponseEntity<MatiereNiveauDto> create(@Valid @RequestBody MatiereNiveauDto dto) {
        MatiereNiveau cree = matiereNiveauService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public MatiereNiveauDto update(@PathVariable UUID id, @Valid @RequestBody MatiereNiveauDto dto) {
        return toDto(matiereNiveauService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        matiereNiveauService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private MatiereNiveau toEntity(MatiereNiveauDto dto) {
        MatiereNiveau mn = new MatiereNiveau();
        mn.setId(dto.id());
        mn.setMatiere(matiereRepository.findById(dto.matiereId())
                .orElseThrow(() -> new ResourceNotFoundException("Matière", dto.matiereId())));
        mn.setNiveau(niveauRepository.findById(dto.niveauId())
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId())));
        mn.setCoefficient(dto.coefficient());
        mn.setVolumeHoraireHebdo(dto.volumeHoraireHebdo());
        mn.setFiliere(dto.filiereId() != null ? filiereRepository.findById(dto.filiereId()).orElse(null) : null);
        return mn;
    }

    private MatiereNiveauDto toDto(MatiereNiveau mn) {
        return new MatiereNiveauDto(mn.getId(), mn.getMatiere().getId(), mn.getNiveau().getId(),
                mn.getCoefficient(), mn.getVolumeHoraireHebdo(), mn.getFiliere() != null ? mn.getFiliere().getId() : null);
    }
}
