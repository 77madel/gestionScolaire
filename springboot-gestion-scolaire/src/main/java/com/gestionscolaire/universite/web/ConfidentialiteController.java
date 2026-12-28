package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.service.AccesPublic;
import com.gestionscolaire.universite.service.ConfidentialiteService;
import com.gestionscolaire.universite.web.DossierDtos.ConfidentialiteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Page publique sur les données personnelles d'une université, lue avant d'ouvrir un dossier (ENF-DCP-02). */
@RestController
@RequestMapping("/api/public/confidentialite")
@RequiredArgsConstructor
public class ConfidentialiteController {

    private final ConfidentialiteService service;
    private final AccesPublic accesPublic;

    @GetMapping("/{universite}")
    public ConfidentialiteDto lire(@PathVariable String universite) {
        return accesPublic.dans(universite, service::lire);
    }
}
