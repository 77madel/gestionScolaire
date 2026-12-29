package com.gestionscolaire.controller;

import com.gestionscolaire.dto.MaJourneeDto;
import com.gestionscolaire.service.MaJourneeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Accueil du secrétariat et de l'économe : leur propre travail, jamais les totaux de l'école. */
@RestController
@RequestMapping("/api/ma-journee")
@RequiredArgsConstructor
public class MaJourneeController {

    private final MaJourneeService service;

    @GetMapping
    public MaJourneeDto lire() {
        return service.lire();
    }
}
