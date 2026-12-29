package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/caisses")
@RequiredArgsConstructor
public class CaisseController {

    private final CaisseJourneeService service;

    @GetMapping("/mienne")
    public MaCaisseDto mienne() {
        return service.mienne();
    }

    @PostMapping("/{id}/compter")
    public CaisseDto compter(@PathVariable UUID id, @Valid @RequestBody ComptageDto dto) {
        return service.compter(id, dto);
    }

    @PostMapping("/{id}/reprendre")
    public CaisseDto reprendre(@PathVariable UUID id) {
        return service.reprendre(id);
    }

    @GetMapping
    public List<CaisseDto> lister(@RequestParam LocalDate debut, @RequestParam LocalDate fin) {
        return service.lister(debut, fin);
    }

    @GetMapping("/{id}")
    public CaisseDetailDto detail(@PathVariable UUID id) {
        return service.detail(id);
    }

    @GetMapping(value = "/{id}/pdf")
    public ResponseEntity<byte[]> etat(@PathVariable UUID id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header("Content-Disposition", "inline; filename=\"etat-de-caisse.pdf\"").body(service.etat(id));
    }

    @PostMapping("/{id}/valider")
    public CaisseDto valider(@PathVariable UUID id) {
        return service.valider(id);
    }

    @PostMapping("/{id}/renvoyer")
    public CaisseDto renvoyer(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return service.renvoyer(id, dto.motif());
    }
}
