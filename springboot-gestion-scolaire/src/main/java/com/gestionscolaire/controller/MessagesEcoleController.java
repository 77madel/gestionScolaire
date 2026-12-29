package com.gestionscolaire.controller;

import com.gestionscolaire.dto.MessagesDtos.*;
import com.gestionscolaire.messages.*;
import com.gestionscolaire.model.MessageVocal;
import com.gestionscolaire.model.enums.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.*;

/** Messages aux familles, annonces, rendez-vous et leurs réglages. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MessagesEcoleController {

    private final AnnoncesEcoleService annonces;
    private final HistoriqueMessagesService historique;
    private final RendezVousService rendezVous;
    private final ReglagesMessagesService reglages;

    @GetMapping("/messages-ecole")
    public Page<MessageFamilleDto> lister(@RequestParam(required = false) TypeMessageFamille type, @RequestParam(required = false) CanalMessageFamille canal, @RequestParam(required = false) StatutMessageFamille statut,
                                          @RequestParam(required = false) UUID annonceId, @RequestParam(defaultValue = "") String q, @PageableDefault(size = 20, sort = "creeLe", direction = Sort.Direction.DESC) Pageable page) {
        return historique.lister(type, canal, statut, annonceId, q, page);
    }

    @GetMapping("/messages-ecole/annonces")
    public Page<AnnonceEcoleDto> annonces(@PageableDefault(size = 10) Pageable page) {
        return annonces.lister(page);
    }

    @PostMapping("/messages-ecole/annonces/estimation")
    public EstimationDto estimer(@Valid @RequestBody AnnonceSaisieDto dto) {
        return annonces.estimer(dto);
    }

    @PostMapping("/messages-ecole/annonces")
    public AnnonceEcoleDto annoncer(@Valid @RequestBody AnnonceSaisieDto dto) {
        return annonces.envoyer(dto);
    }

    @GetMapping("/messages-ecole/numeros")
    public List<NumeroAVerifierDto> numeros() {
        return historique.numerosAVerifier();
    }

    @PostMapping("/messages-ecole/numeros/{tuteurId}/bon")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void numeroBon(@PathVariable UUID tuteurId) {
        historique.numeroBon(tuteurId);
    }

    @GetMapping("/rendez-vous")
    public List<RendezVousDto> rendezVous(@RequestParam LocalDate du, @RequestParam LocalDate au) {
        return rendezVous.lister(du, au);
    }

    @PostMapping("/rendez-vous")
    public Map<String, Integer> proposer(@Valid @RequestBody RendezVousSaisiDto dto) {
        return Map.of("familles", rendezVous.proposer(dto));
    }

    @PostMapping("/rendez-vous/{id}")
    public RendezVousDto suivre(@PathVariable UUID id, @Valid @RequestBody SuiteRendezVousDto dto) {
        return rendezVous.suivre(id, dto);
    }

    @GetMapping("/reglage-messages")
    public EtatMessagesDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/reglage-messages")
    public EtatMessagesDto regler(@Valid @RequestBody ReglageMessagesDto dto) {
        return reglages.regler(dto);
    }

    @PostMapping("/reglage-messages/accords")
    public Map<String, Integer> demanderLesAccords() {
        return Map.of("familles", reglages.demanderLesAccords());
    }

    @GetMapping("/reglage-messages/modeles")
    public List<ModeleMessageDto> modeles() {
        return reglages.modeles();
    }

    @PutMapping("/reglage-messages/modeles/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ecrire(@PathVariable TypeMessageFamille type, @Valid @RequestBody ModeleSaisiDto dto) {
        reglages.ecrire(type, dto);
    }

    @GetMapping("/reglage-messages/modeles/{type}/voix")
    public ResponseEntity<byte[]> voix(@PathVariable TypeMessageFamille type, @RequestParam String langue) {
        return son(reglages.voix(type, langue));
    }

    @PostMapping("/reglage-messages/modeles/{type}/voix")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enregistrerVoix(@PathVariable TypeMessageFamille type, @RequestParam String langue, @RequestParam MultipartFile fichier) {
        reglages.enregistrerVoix(type, langue, fichier);
    }

    @DeleteMapping("/reglage-messages/modeles/{type}/voix")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerVoix(@PathVariable TypeMessageFamille type, @RequestParam String langue) {
        reglages.retirerVoix(type, langue);
    }

    static ResponseEntity<byte[]> son(MessageVocal v) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(v.getFormat())).header("X-Content-Type-Options", "nosniff").body(v.getContenu());
    }
}
