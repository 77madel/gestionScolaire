package com.gestionscolaire.controller;

import com.gestionscolaire.dto.NiveauDto;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.service.NiveauService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/niveaux")
@RequiredArgsConstructor
public class NiveauController {

    private final NiveauService niveauService;

    @GetMapping
    public List<NiveauDto> findAll() {
        return niveauService.findAll().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public NiveauDto findById(@PathVariable UUID id) {
        return toDto(niveauService.findById(id));
    }

    @GetMapping("/{ordre}/suivant")
    public ResponseEntity<NiveauDto> niveauSuivant(@PathVariable Integer ordre) {
        return niveauService.niveauSuivant(ordre)
                .map(n -> ResponseEntity.ok(toDto(n)))
                .orElse(ResponseEntity.noContent().build());
    }

    @PostMapping
    public ResponseEntity<NiveauDto> create(@Valid @RequestBody NiveauDto dto) {
        Niveau cree = niveauService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public NiveauDto update(@PathVariable UUID id, @Valid @RequestBody NiveauDto dto) {
        return toDto(niveauService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        niveauService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Niveau toEntity(NiveauDto dto) {
        return Niveau.builder().id(dto.id()).libelle(dto.libelle()).ordre(dto.ordre()).cycle(dto.cycle()).bareme(dto.bareme()).build();
    }

    private NiveauDto toDto(Niveau n) {
        return new NiveauDto(n.getId(), n.getLibelle(), n.getOrdre(), n.getCycle(), n.getBareme());
    }
}
