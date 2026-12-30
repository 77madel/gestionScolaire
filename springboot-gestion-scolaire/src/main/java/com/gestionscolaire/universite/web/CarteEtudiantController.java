package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.CarteEtudiantService;
import com.gestionscolaire.universite.service.InscriptionUniversitaireService;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.CartesDto;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.EditionDto;
import com.gestionscolaire.universite.web.CarteEtudiantDtos.SuiviCarte;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

/** Édition des cartes d'étudiant par la scolarité. */
@RestController
@RequestMapping("/api/universite/cartes")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class CarteEtudiantController {

    private final CarteEtudiantService service;

    @GetMapping
    public CartesDto cartes(@RequestParam UUID annee, @RequestParam(required = false) String recherche, @RequestParam(required = false) UUID formation,
                            @RequestParam(required = false) Set<SuiviCarte> suivi, @RequestParam(defaultValue = "0") int page) {
        return service.lister(annee, recherche, formation, suivi, page);
    }

    @PostMapping
    public ResponseEntity<byte[]> editer(@Valid @RequestBody EditionDto dto) {
        InscriptionUniversitaireService.Document document = service.editer(dto.inscriptions());
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }

    @PostMapping("/{inscriptionId}/perdue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void declarerPerdue(@PathVariable UUID inscriptionId) {
        service.declarerPerdue(inscriptionId);
    }
}
