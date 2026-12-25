package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.InscriptionUniversitaireService;
import com.gestionscolaire.universite.web.ScolariteDto.*;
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

    private static final MediaType EXCEL =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final InscriptionUniversitaireService inscriptionService;

    @GetMapping("/inscriptions")
    public List<InscriptionResumeDto> inscriptions(@RequestParam UUID annee) {
        return inscriptionService.lister(annee);
    }

    @GetMapping("/inscriptions/liste")
    public ResponseEntity<byte[]> liste(@RequestParam UUID annee, @RequestParam(required = false) UUID formation,
                                        @RequestParam(required = false) Integer niveau) {
        InscriptionUniversitaireService.Document document = inscriptionService.listeNominative(annee, formation, niveau);
        return Telechargement.reponse(document.nom(), EXCEL, document.contenu());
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

    @PostMapping("/inscriptions/{id}/versements")
    @ResponseStatus(HttpStatus.CREATED)
    public InscriptionDto verser(@PathVariable UUID id, @Valid @RequestBody VersementSaisieDto dto) {
        return inscriptionService.verser(id, dto);
    }

    @PostMapping("/inscriptions/{id}/versements/{versementId}/annuler")
    public InscriptionDto annulerVersement(@PathVariable UUID id, @PathVariable UUID versementId, @Valid @RequestBody MotifDto dto) {
        return inscriptionService.annulerVersement(id, versementId, dto.motif());
    }

    @GetMapping("/inscriptions/{id}/versements/{versementId}/recu")
    public ResponseEntity<byte[]> recu(@PathVariable UUID id, @PathVariable UUID versementId) {
        InscriptionUniversitaireService.Document document = inscriptionService.recu(id, versementId);
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }

    @PostMapping("/inscriptions/{id}/derogation")
    public InscriptionDto accorderDerogation(@PathVariable UUID id, @Valid @RequestBody DerogationDto dto) {
        return inscriptionService.accorderDerogation(id, dto);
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
