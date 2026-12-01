package com.gestionscolaire.controller;

import com.gestionscolaire.dto.FiliereDto;
import com.gestionscolaire.model.Filiere;
import com.gestionscolaire.service.FiliereService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/filieres")
@RequiredArgsConstructor
public class FiliereController {

    private final FiliereService filiereService;

    @GetMapping
    public List<FiliereDto> findAll() {
        return filiereService.findAll().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public FiliereDto findById(@PathVariable UUID id) {
        return toDto(filiereService.findById(id));
    }

    @PostMapping
    public ResponseEntity<FiliereDto> create(@Valid @RequestBody FiliereDto dto) {
        Filiere creee = filiereService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(creee));
    }

    @PutMapping("/{id}")
    public FiliereDto update(@PathVariable UUID id, @Valid @RequestBody FiliereDto dto) {
        return toDto(filiereService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        filiereService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Filiere toEntity(FiliereDto dto) {
        return Filiere.builder().id(dto.id()).libelle(dto.libelle()).code(dto.code()).build();
    }

    private FiliereDto toDto(Filiere f) {
        return new FiliereDto(f.getId(), f.getLibelle(), f.getCode());
    }
}
