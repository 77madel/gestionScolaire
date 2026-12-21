package com.gestionscolaire.controller;

import com.gestionscolaire.dto.PeriodeDto;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.service.PeriodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/periodes")
@RequiredArgsConstructor
public class PeriodeController {

    private final PeriodeService periodeService;
    private final AnneeScolaireRepository anneeScolaireRepository;

    @GetMapping
    public List<PeriodeDto> findByAnneeScolaire(@RequestParam UUID anneeScolaireId) {
        return periodeService.findByAnneeScolaire(anneeScolaireId).stream().map(this::toDto).toList();
    }

    /** Paramétrage des périodes de l'établissement (lecture : tout rôle ; modification : direction, cf. SecurityConfig). */
    @GetMapping("/parametrage")
    public com.gestionscolaire.dto.ParametragePeriodesDto parametrage() {
        return periodeService.getParametrage();
    }

    @PutMapping("/parametrage")
    public com.gestionscolaire.dto.ParametragePeriodesDto modifierParametrage(@RequestBody com.gestionscolaire.dto.ParametragePeriodesDto dto) {
        return periodeService.modifierParametrage(dto);
    }

    @GetMapping("/{id}")
    public PeriodeDto findById(@PathVariable UUID id) {
        return toDto(periodeService.findById(id));
    }

    @GetMapping("/{id}/saisie-ouverte")
    public boolean saisieOuverte(@PathVariable UUID id) {
        return periodeService.saisieEncoreOuverte(id);
    }

    @PostMapping
    public ResponseEntity<PeriodeDto> create(@Valid @RequestBody PeriodeDto dto) {
        Periode cree = periodeService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public PeriodeDto update(@PathVariable UUID id, @Valid @RequestBody PeriodeDto dto) {
        return toDto(periodeService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        periodeService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    /** Marque cette période comme "finale" (base de la proposition automatique de fin d'année). */
    @PostMapping("/{id}/marquer-finale")
    public PeriodeDto marquerFinale(@PathVariable UUID id) {
        return toDto(periodeService.marquerFinale(id));
    }

    private Periode toEntity(PeriodeDto dto) {
        Periode p = new Periode();
        p.setId(dto.id());
        anneeScolaireRepository.findById(dto.anneeScolaireId()).ifPresent(p::setAnneeScolaire);
        p.setLibelle(dto.libelle());
        p.setDateDebut(dto.dateDebut());
        p.setDateFin(dto.dateFin());
        p.setDateLimiteSaisieNotes(dto.dateLimiteSaisieNotes());
        p.setPeriodeFinale(dto.periodeFinale());
        return p;
    }

    private PeriodeDto toDto(Periode p) {
        return new PeriodeDto(p.getId(), p.getLibelle(), p.getAnneeScolaire().getId(), p.getDateDebut(),
                p.getDateFin(), p.getDateLimiteSaisieNotes(), p.isPeriodeFinale());
    }
}
