package com.gestionscolaire.controller;

import com.gestionscolaire.dto.PreinscriptionDtos.*;
import com.gestionscolaire.model.enums.TypePieceJustificative;
import com.gestionscolaire.service.AdressePublique;
import com.gestionscolaire.service.PreinscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Préinscription sans compte (cf. SecurityConfig). Le numéro et le code voyagent en en-têtes, jamais dans l'adresse. */
@RestController
@RequestMapping("/api/public/preinscriptions/{ecole}")
@RequiredArgsConstructor
public class PreinscriptionPubliqueController {

    private static final String NUMERO = "X-Preinscription-Numero";
    private static final String CODE = "X-Preinscription-Code";

    private final PreinscriptionService service;
    private final AdressePublique adresse;

    @GetMapping
    public AccueilDto accueil(@PathVariable String ecole) {
        return PreinscriptionService.dans(adresse, ecole, service::accueil);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccesDto deposer(@PathVariable String ecole, @Valid @RequestBody DemandeDto dto) {
        return PreinscriptionService.dans(adresse, ecole, () -> service.deposer(dto));
    }

    @GetMapping("/suivi")
    public SuiviDto suivre(@PathVariable String ecole, @RequestHeader(NUMERO) String numero, @RequestHeader(CODE) String code) {
        return PreinscriptionService.dans(adresse, ecole, () -> service.suivre(numero, code));
    }

    @PostMapping(value = "/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SuiviDto joindre(@PathVariable String ecole, @RequestHeader(NUMERO) String numero, @RequestHeader(CODE) String code, @RequestParam TypePieceJustificative type,
                            @RequestParam MultipartFile fichier) {
        return PreinscriptionService.dans(adresse, ecole, () -> service.joindre(numero, code, type, fichier));
    }
}
