package com.gestionscolaire.controller;

import com.gestionscolaire.dto.ChapitreCrudDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Chapitre;
import com.gestionscolaire.repository.ChapitreRepository;
import com.gestionscolaire.repository.CoursRepository;
import com.gestionscolaire.service.ChapitreService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** CRUD administration/enseignant (structure plate ; cf. EspaceEleveCoursController pour l'arborescence). */
@RestController
@RequestMapping("/api/chapitres")
@RequiredArgsConstructor
public class ChapitreController {

    private final ChapitreService chapitreService;
    private final CoursRepository coursRepository;
    private final ChapitreRepository chapitreRepository;

    @GetMapping("/{id}")
    public ChapitreCrudDto findById(@PathVariable UUID id) {
        return toDto(chapitreService.findById(id));
    }

    @GetMapping("/cours/{coursId}")
    public List<ChapitreCrudDto> findByCours(@PathVariable UUID coursId) {
        return chapitreService.findByCours(coursId).stream().map(this::toDto).toList();
    }

    @PostMapping
    public ResponseEntity<ChapitreCrudDto> create(@RequestBody ChapitreCrudDto dto) {
        Chapitre cree = chapitreService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public ChapitreCrudDto update(@PathVariable UUID id, @RequestBody ChapitreCrudDto dto) {
        return toDto(chapitreService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        chapitreService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Chapitre toEntity(ChapitreCrudDto dto) {
        Chapitre ch = new Chapitre();
        ch.setId(dto.id());
        ch.setTitre(dto.titre());
        ch.setOrdre(dto.ordre());
        ch.setCours(coursRepository.findById(dto.coursId())
                .orElseThrow(() -> new ResourceNotFoundException("Cours", dto.coursId())));
        if (dto.chapitreParentId() != null) {
            ch.setChapitreParent(chapitreRepository.findById(dto.chapitreParentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Chapitre parent", dto.chapitreParentId())));
        }
        return ch;
    }

    private ChapitreCrudDto toDto(Chapitre ch) {
        return new ChapitreCrudDto(ch.getId(), ch.getTitre(), ch.getOrdre(), ch.getCours().getId(),
                ch.getChapitreParent() != null ? ch.getChapitreParent().getId() : null);
    }
}
