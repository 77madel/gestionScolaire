package com.gestionscolaire.controller;

import com.gestionscolaire.dto.SalleDto;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.service.SalleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/salles")
@RequiredArgsConstructor
public class SalleController {

    private final SalleService salleService;

    @GetMapping
    public List<SalleDto> findAll() {
        return salleService.findAll().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public SalleDto findById(@PathVariable UUID id) {
        return toDto(salleService.findById(id));
    }

    @PostMapping
    public ResponseEntity<SalleDto> create(@Valid @RequestBody SalleDto dto) {
        Salle cree = salleService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public SalleDto update(@PathVariable UUID id, @Valid @RequestBody SalleDto dto) {
        return toDto(salleService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        salleService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Salle toEntity(SalleDto dto) {
        return Salle.builder().id(dto.id()).nom(dto.nom()).capacite(dto.capacite())
                .typeEquipement(dto.typeEquipement()).build();
    }

    private SalleDto toDto(Salle s) {
        return new SalleDto(s.getId(), s.getNom(), s.getCapacite(), s.getTypeEquipement());
    }
}
