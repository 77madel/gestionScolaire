package com.gestionscolaire.universite.web;

import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.universite.service.AccueilEnseignantService;
import com.gestionscolaire.universite.web.AccueilEnseignantDtos.AccueilEnseignantDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/universite/mon-accueil")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class AccueilEnseignantController {

    private final AccueilEnseignantService service;

    @GetMapping
    public AccueilEnseignantDto accueil() {
        return service.accueil();
    }
}
