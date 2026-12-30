package com.gestionscolaire.controller;

import com.gestionscolaire.dto.SansInternetDtos.*;
import com.gestionscolaire.service.InscriptionSansInternetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inscriptions/sans-internet")
@RequiredArgsConstructor
@PreAuthorize("@roles.un('ADMINISTRATEUR','SECRETARIAT')")
public class InscriptionSansInternetController {

    private final InscriptionSansInternetService service;

    @GetMapping
    public PreparationInscriptionDto preparer() {
        return service.preparer();
    }

    @PostMapping
    public FicheEnregistreeDto enregistrer(@Valid @RequestBody FicheSaisieDto dto) {
        return service.enregistrer(dto);
    }
}
