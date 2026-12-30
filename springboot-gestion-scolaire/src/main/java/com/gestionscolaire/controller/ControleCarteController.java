package com.gestionscolaire.controller;

import com.gestionscolaire.service.CarteEleveService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrôle d'une carte d'élève sans compte : « valide » ou « non valide », rien d'autre (CRT-04). */
@RestController
@RequestMapping("/api/public/cartes-eleves")
@RequiredArgsConstructor
public class ControleCarteController {

    private final CarteEleveService carteEleveService;

    public record EtatCarte(boolean valide) {
    }

    @GetMapping("/{code}")
    public EtatCarte etat(@PathVariable String code) {
        return new EtatCarte(carteEleveService.estValide(code));
    }
}
