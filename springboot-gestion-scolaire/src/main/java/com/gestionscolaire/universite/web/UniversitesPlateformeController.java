package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.service.UniversitesPlateformeService;
import com.gestionscolaire.dto.FicheUniversiteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Chiffres de chaque université, réservés au SUPER_ADMIN - cf. SecurityConfig. */
@RestController
@RequestMapping("/api/statistiques/plateforme/universites")
@RequiredArgsConstructor
public class UniversitesPlateformeController {

    private final UniversitesPlateformeService service;

    @GetMapping
    public List<FicheUniversiteDto> universites() {
        return service.universites();
    }
}
