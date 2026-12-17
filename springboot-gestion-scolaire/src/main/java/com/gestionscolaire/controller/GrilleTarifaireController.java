package com.gestionscolaire.controller;

import com.gestionscolaire.dto.GrilleTarifaireDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.GrilleTarifaire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.service.GrilleTarifaireService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Paramétrage des montants attendus (frais d'inscription + scolarité) par niveau et par année. */
@RestController
@RequestMapping("/api/grilles-tarifaires")
@RequiredArgsConstructor
public class GrilleTarifaireController {

    private final GrilleTarifaireService grilleTarifaireService;
    private final NiveauRepository niveauRepository;
    private final ClasseRepository classeRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;

    @GetMapping
    public List<GrilleTarifaireDto> findByAnneeScolaire(@RequestParam UUID anneeScolaireId) {
        return grilleTarifaireService.findByAnneeScolaire(anneeScolaireId).stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public GrilleTarifaireDto findById(@PathVariable UUID id) {
        return toDto(grilleTarifaireService.findById(id));
    }

    @PostMapping
    public ResponseEntity<GrilleTarifaireDto> create(@Valid @RequestBody GrilleTarifaireDto dto) {
        GrilleTarifaire cree = grilleTarifaireService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public GrilleTarifaireDto update(@PathVariable UUID id, @Valid @RequestBody GrilleTarifaireDto dto) {
        return toDto(grilleTarifaireService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        grilleTarifaireService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private GrilleTarifaire toEntity(GrilleTarifaireDto dto) {
        GrilleTarifaire g = new GrilleTarifaire();
        g.setId(dto.id());
        g.setNiveau(niveauRepository.findById(dto.niveauId())
                .orElseThrow(() -> new ResourceNotFoundException("Niveau", dto.niveauId())));
        if (dto.classeId() != null) {
            g.setClasse(classeRepository.findById(dto.classeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Classe", dto.classeId())));
        }
        g.setAnneeScolaire(anneeScolaireRepository.findById(dto.anneeScolaireId())
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId())));
        g.setMontantFraisInscription(dto.montantFraisInscription());
        g.setMontantScolariteAnnuelle(dto.montantScolariteAnnuelle());
        return g;
    }

    private GrilleTarifaireDto toDto(GrilleTarifaire g) {
        return new GrilleTarifaireDto(g.getId(), g.getNiveau().getId(), g.getClasse() != null ? g.getClasse().getId() : null,
                g.getAnneeScolaire().getId(), g.getMontantFraisInscription(), g.getMontantScolariteAnnuelle(),
                g.getNiveau().getLibelle(), g.getClasse() != null ? g.getClasse().getNom() : null);
    }
}
