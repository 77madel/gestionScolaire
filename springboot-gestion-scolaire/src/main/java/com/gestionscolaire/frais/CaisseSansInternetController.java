package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.MotifDto;
import com.gestionscolaire.dto.SansInternetDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/caisses/sans-internet")
@RequiredArgsConstructor
public class CaisseSansInternetController {

    private final CaisseSansInternetService service;

    @GetMapping
    public SuiviCaisseDto suivi() {
        return service.suivi();
    }

    @PostMapping("/preparer")
    public PreparationCaisseDto preparer(@Valid @RequestBody PosteDemandeDto dto) {
        return service.preparer(dto);
    }

    @PostMapping
    public RecuSansInternetDto recevoir(@Valid @RequestBody RecuEnvoyeDto dto) {
        return service.recevoir(dto);
    }

    @PostMapping("/{id}/reprendre")
    public RecuSansInternetDto reprendre(@PathVariable UUID id, @Valid @RequestBody ReprendreRecuDto dto) {
        return service.reprendre(id, dto);
    }

    @PostMapping("/{id}/annuler")
    public RecuSansInternetDto annuler(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return service.annuler(id, dto.motif());
    }
}
