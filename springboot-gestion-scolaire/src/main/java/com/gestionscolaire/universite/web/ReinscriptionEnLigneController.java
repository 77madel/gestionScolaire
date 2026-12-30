package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.InscriptionUniversitaireService;
import com.gestionscolaire.universite.service.ReinscriptionEnLigneService;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AccesDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.AttenduDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.AutorisationDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.SelectionDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Travail de la scolarité sur les réinscriptions en ligne : décisions et codes d'accès. */
@RestController
@RequestMapping("/api/universite/reinscriptions")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class ReinscriptionEnLigneController {

    private final ReinscriptionEnLigneService service;

    @GetMapping
    public List<AttenduDto> attendus(@RequestParam UUID annee) {
        return service.attendus(annee);
    }

    @PostMapping
    public List<AttenduDto> autoriser(@Valid @RequestBody AutorisationDto dto) {
        return service.autoriser(dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(@PathVariable UUID id) {
        service.retirer(id);
    }

    @PostMapping("/{id}/nouveau-code")
    public AccesDto nouveauCode(@PathVariable UUID id) {
        return service.nouveauCode(id);
    }

    @PostMapping("/codes")
    public ResponseEntity<byte[]> codes(@Valid @RequestBody SelectionDto dto) {
        InscriptionUniversitaireService.Document document = service.codes(dto.ids());
        return Telechargement.reponse(document.nom(), Telechargement.EXCEL, document.contenu());
    }
}
