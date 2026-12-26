package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.service.ReleveService;
import com.gestionscolaire.universite.web.JuryDtos.VerificationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Vérification d'un relevé par son QR code ou son code, sans compte (EF-DIP-04). */
@RestController
@RequestMapping("/api/public/releves")
@RequiredArgsConstructor
public class RelevePublicController {

    private final ReleveService service;

    @GetMapping("/{code}")
    public VerificationDto verifier(@PathVariable String code) {
        return service.verifier(code);
    }
}
