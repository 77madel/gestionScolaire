package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.service.VerificationDocument;
import com.gestionscolaire.universite.web.DiplomeDtos.DocumentPublicDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Vérification d'une attestation ou d'un diplôme, sans compte (PR-18). */
@RestController
@RequestMapping("/api/public/documents")
@RequiredArgsConstructor
public class DocumentPublicController {

    private final VerificationDocument service;

    @GetMapping("/{code}")
    public DocumentPublicDto parCode(@PathVariable String code) {
        return service.parCode(code);
    }

    @GetMapping("/universites/{universite}")
    public Map<String, String> universite(@PathVariable String universite) {
        return Map.of("nom", service.universite(universite));
    }

    @GetMapping("/universites/{universite}/{numero}")
    public DocumentPublicDto parNumero(@PathVariable String universite, @PathVariable String numero, @RequestParam String nom) {
        return service.parNumero(universite, numero, nom);
    }
}
