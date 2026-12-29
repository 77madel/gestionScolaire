package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.TarifDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tarifs-scolarite")
@RequiredArgsConstructor
public class TarifController {

    private final TarifService service;

    @GetMapping
    public List<TarifDto> lister(@RequestParam UUID anneeScolaireId) {
        return service.lister(anneeScolaireId);
    }

    @PutMapping
    public List<TarifDto> enregistrer(@Valid @RequestBody TarifDto dto) {
        return service.enregistrer(dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        service.supprimer(id);
    }
}
