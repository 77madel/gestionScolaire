package com.gestionscolaire.controller;

import com.gestionscolaire.dto.AnneeScolaireDto;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.service.AnneeScolaireService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/annees-scolaires")
@RequiredArgsConstructor
public class AnneeScolaireController {

    private final AnneeScolaireService anneeScolaireService;

    @GetMapping
    public List<AnneeScolaireDto> findAll() {
        return anneeScolaireService.findAll().stream().map(this::toDto).toList();
    }

    @GetMapping("/active")
    public AnneeScolaireDto findActive() {
        return toDto(anneeScolaireService.findActive());
    }

    @GetMapping("/{id}")
    public AnneeScolaireDto findById(@PathVariable UUID id) {
        return toDto(anneeScolaireService.findById(id));
    }

    @PostMapping
    public ResponseEntity<AnneeScolaireDto> create(@Valid @RequestBody AnneeScolaireDto dto) {
        AnneeScolaire cree = anneeScolaireService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public AnneeScolaireDto update(@PathVariable UUID id, @Valid @RequestBody AnneeScolaireDto dto) {
        return toDto(anneeScolaireService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        anneeScolaireService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    /** Active cette année (et archive automatiquement l'ancienne année active) - une seule à la fois. */
    @PostMapping("/{id}/activer")
    public AnneeScolaireDto activer(@PathVariable UUID id) {
        return toDto(anneeScolaireService.activer(id));
    }

    private AnneeScolaire toEntity(AnneeScolaireDto dto) {
        return AnneeScolaire.builder()
                .id(dto.id())
                .libelle(dto.libelle())
                .dateDebut(dto.dateDebut())
                .dateFin(dto.dateFin())
                // Par défaut archivée à la création : l'activation est une action explicite et distincte
                // (cf. activer()) pour éviter qu'une simple création ne désynchronise l'année active.
                .statut(dto.statut() != null ? dto.statut() : StatutAnneeScolaire.ARCHIVEE)
                .build();
    }

    private AnneeScolaireDto toDto(AnneeScolaire a) {
        return new AnneeScolaireDto(a.getId(), a.getLibelle(), a.getDateDebut(), a.getDateFin(), a.getStatut());
    }
}
