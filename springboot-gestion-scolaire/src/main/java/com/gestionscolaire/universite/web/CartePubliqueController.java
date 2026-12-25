package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.service.CarteEtudiantService;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.ControleDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrôle d'une carte par son QR code, sans compte (EF-DOS-03). */
@RestController
@RequestMapping("/api/public/cartes")
@RequiredArgsConstructor
public class CartePubliqueController {

    private final CarteEtudiantService service;

    @GetMapping("/{code}")
    public ControleDto controler(@PathVariable String code) {
        return service.controler(code);
    }
}
