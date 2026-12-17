package com.gestionscolaire.controller;

import com.gestionscolaire.dto.EcheanceScolariteDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.EcheanceScolarite;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.service.EcheanceScolariteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Paramétrage de l'échéancier (dates limites + montants attendus) des tranches de scolarité. */
@RestController
@RequestMapping("/api/echeances-scolarite")
@RequiredArgsConstructor
public class EcheanceScolariteController {

    private final EcheanceScolariteService echeanceScolariteService;
    private final NiveauRepository niveauRepository;
    private final ClasseRepository classeRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;

    @GetMapping
    public List<EcheanceScolariteDto> findByAnneeScolaire(@RequestParam UUID anneeScolaireId) {
        return echeanceScolariteService.findByAnneeScolaire(anneeScolaireId).stream().map(this::toDto).toList();
    }

    @PostMapping
    public ResponseEntity<EcheanceScolariteDto> create(@Valid @RequestBody EcheanceScolariteDto dto) {
        EcheanceScolarite cree = echeanceScolariteService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public EcheanceScolariteDto update(@PathVariable UUID id, @Valid @RequestBody EcheanceScolariteDto dto) {
        return toDto(echeanceScolariteService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        echeanceScolariteService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private EcheanceScolarite toEntity(EcheanceScolariteDto dto) {
        EcheanceScolarite e = new EcheanceScolarite();
        e.setId(dto.id());
        e.setNiveau(niveauRepository.findById(dto.niveauId())
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId())));
        if (dto.classeId() != null) {
            e.setClasse(classeRepository.findById(dto.classeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId())));
        }
        e.setAnneeScolaire(anneeScolaireRepository.findById(dto.anneeScolaireId())
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId())));
        e.setLibelle(dto.libelle());
        e.setDateEcheance(dto.dateEcheance());
        e.setMontant(dto.montant());
        return e;
    }

    private EcheanceScolariteDto toDto(EcheanceScolarite e) {
        return new EcheanceScolariteDto(e.getId(), e.getNiveau().getId(), e.getClasse() != null ? e.getClasse().getId() : null,
                e.getAnneeScolaire().getId(), e.getLibelle(), e.getDateEcheance(), e.getMontant(),
                e.getNiveau().getLibelle(), e.getClasse() != null ? e.getClasse().getNom() : null);
    }
}
