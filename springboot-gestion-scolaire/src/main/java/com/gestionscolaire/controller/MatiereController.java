package com.gestionscolaire.controller;

import com.gestionscolaire.dto.MatiereDto;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.service.MatiereService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/matieres")
@RequiredArgsConstructor
public class MatiereController {

    private final MatiereService matiereService;

    @GetMapping
    public List<MatiereDto> findAll() {
        return matiereService.findAll().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public MatiereDto findById(@PathVariable UUID id) {
        return toDto(matiereService.findById(id));
    }

    @PostMapping
    public ResponseEntity<MatiereDto> create(@Valid @RequestBody MatiereDto dto) {
        Matiere cree = matiereService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public MatiereDto update(@PathVariable UUID id, @Valid @RequestBody MatiereDto dto) {
        return toDto(matiereService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        matiereService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Matiere toEntity(MatiereDto dto) {
        return Matiere.builder().id(dto.id()).libelle(dto.libelle()).code(dto.code()).typeSalle(dto.typeSalle() == null || dto.typeSalle().isBlank() ? null : dto.typeSalle().trim()).build();
    }

    private MatiereDto toDto(Matiere m) {
        return new MatiereDto(m.getId(), m.getLibelle(), m.getCode(), m.getTypeSalle());
    }
}
