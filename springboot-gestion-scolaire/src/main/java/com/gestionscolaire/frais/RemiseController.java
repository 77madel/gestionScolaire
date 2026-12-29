package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/remises-scolarite")
@RequiredArgsConstructor
public class RemiseController {

    private final RemiseScolariteService service;

    @GetMapping
    public RemisesEleveDto deLEleve(@RequestParam UUID inscriptionId) {
        return service.deLEleve(inscriptionId);
    }

    @GetMapping("/annee/{anneeScolaireId}")
    public List<RemiseDto> deLAnnee(@PathVariable UUID anneeScolaireId) {
        return service.deLAnnee(anneeScolaireId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RemiseDto demander(@Valid @RequestBody RemiseSaisieDto dto) {
        return service.demander(dto);
    }

    @PostMapping("/{id}/accorder")
    public RemiseDto accorder(@PathVariable UUID id) {
        return service.accorder(id);
    }

    @PostMapping("/{id}/refuser")
    public RemiseDto refuser(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return service.refuser(id, dto.motif());
    }

    @PostMapping("/{id}/retirer")
    public RemiseDto retirer(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return service.retirer(id, dto.motif());
    }
}
