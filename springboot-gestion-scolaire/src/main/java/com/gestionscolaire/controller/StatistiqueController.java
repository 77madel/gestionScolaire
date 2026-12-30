package com.gestionscolaire.controller;

import com.gestionscolaire.dto.StatistiquesPlateformeDto;
import com.gestionscolaire.service.StatistiquePlateformeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


/** Chiffres de la plateforme. Ceux d'une école sont dans PilotageEcoleController. */
@RestController
@RequestMapping("/api/statistiques")
@RequiredArgsConstructor
public class StatistiqueController {

    private final StatistiquePlateformeService statistiquePlateformeService;

    /** Agrégats tous établissements confondus, réservé au SUPER_ADMIN - cf. SecurityConfig. */
    @GetMapping("/plateforme")
    public StatistiquesPlateformeDto plateforme() {
        return statistiquePlateformeService.genererStatistiquesPlateforme();
    }
}
