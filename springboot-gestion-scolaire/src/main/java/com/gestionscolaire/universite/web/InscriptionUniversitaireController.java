package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.InscriptionUniversitaireService;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.web.ScolariteDto.*;
import com.gestionscolaire.universite.web.ScolariteDto.AutorisationPrerequisDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Inscriptions administratives et pédagogiques des étudiants. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class InscriptionUniversitaireController {

    private final InscriptionUniversitaireService inscriptionService;

    @GetMapping("/inscriptions")
    public InscriptionsDto inscriptions(@RequestParam UUID annee, @RequestParam(required = false) String recherche, @RequestParam(required = false) UUID formation,
                                        @RequestParam(required = false) Integer niveau, @RequestParam(required = false) StatutInscription statut, @RequestParam(defaultValue = "0") int page) {
        return inscriptionService.lister(annee, recherche, formation, niveau, statut, page);
    }

    @GetMapping("/inscriptions/liste")
    public ResponseEntity<byte[]> liste(@RequestParam UUID annee, @RequestParam(required = false) UUID formation,
                                        @RequestParam(required = false) Integer niveau) {
        InscriptionUniversitaireService.Document document = inscriptionService.listeNominative(annee, formation, niveau);
        return Telechargement.reponse(document.nom(), Telechargement.EXCEL, document.contenu());
    }

    @GetMapping("/inscriptions/{id}")
    public InscriptionDto inscription(@PathVariable UUID id) {
        return inscriptionService.detail(id);
    }

    @PostMapping("/candidatures/{id}/inscrire")
    @ResponseStatus(HttpStatus.CREATED)
    public InscriptionDto inscrireAdmis(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean confirme) {
        return inscriptionService.inscrireAdmis(id, confirme);
    }

    @PostMapping("/inscriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public InscriptionDto reinscrire(@Valid @RequestBody ReinscriptionDto dto) {
        return inscriptionService.reinscrire(dto);
    }

    @PutMapping("/inscriptions/{id}/statut-frais")
    public InscriptionDto changerStatutTarif(@PathVariable UUID id, @Valid @RequestBody StatutTarifDto dto) {
        return inscriptionService.changerStatutTarif(id, dto.statut());
    }

    @PutMapping("/inscriptions/{id}/nationalite")
    public InscriptionDto changerNationalite(@PathVariable UUID id, @Valid @RequestBody NationaliteDto dto) {
        return inscriptionService.changerNationalite(id, dto.nationalite());
    }

    @PostMapping("/inscriptions/{id}/derogation")
    public InscriptionDto accorderDerogation(@PathVariable UUID id, @Valid @RequestBody DerogationDto dto) {
        return inscriptionService.accorderDerogation(id, dto);
    }

    @PostMapping("/inscriptions/{id}/prerequis")
    public InscriptionDto autoriserSansPrerequis(@PathVariable UUID id, @Valid @RequestBody AutorisationPrerequisDto dto) {
        return inscriptionService.autoriserSansPrerequis(id, dto.motif());
    }

    @PostMapping("/inscriptions/{id}/valider")
    public InscriptionDto valider(@PathVariable UUID id) {
        return inscriptionService.valider(id);
    }

    @PostMapping("/inscriptions/{id}/annuler")
    public InscriptionDto annuler(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return inscriptionService.annuler(id, dto.motif());
    }

    @PutMapping("/inscriptions/{id}/options")
    public InscriptionDto choisirOptions(@PathVariable UUID id, @Valid @RequestBody ChoixUeDto dto) {
        return inscriptionService.choisirOptions(id, dto.options());
    }

    @GetMapping("/inscriptions/{id}/certificat")
    public ResponseEntity<byte[]> certificat(@PathVariable UUID id) {
        InscriptionUniversitaireService.Document document = inscriptionService.certificat(id);
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }
}
