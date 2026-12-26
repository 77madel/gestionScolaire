package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.service.PaiementService;
import com.gestionscolaire.universite.web.FinanceDtos.RecuPublicDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vérification d'un reçu par son QR code, sans compte (EF-FIN-05). */
@RestController
@RequestMapping("/api/public/recus")
@RequiredArgsConstructor
public class RecuPublicController {

    private final PaiementService service;

    @GetMapping("/{code}")
    public RecuPublicDto verifier(@PathVariable String code) {
        return service.verifier(code);
    }
}
