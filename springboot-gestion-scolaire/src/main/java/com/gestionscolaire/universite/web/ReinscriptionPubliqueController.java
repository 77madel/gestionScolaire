package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.universite.service.AccesPublic;
import com.gestionscolaire.universite.service.InscriptionUniversitaireService;
import com.gestionscolaire.universite.service.ReinscriptionEnLigneService;
import com.gestionscolaire.universite.web.ReinscriptionDtos.CoordonneesDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.DossierReinscriptionDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Réinscription par l'étudiant, sans compte : matricule et code en en-têtes, comme pour une candidature. */
@RestController
@RequestMapping("/api/public/reinscriptions/{universite}")
@RequiredArgsConstructor
public class ReinscriptionPubliqueController {

    private static final String MATRICULE = "X-Etudiant-Matricule";
    private static final String CODE = "X-Etudiant-Code";

    private final ReinscriptionEnLigneService service;
    private final AccesPublic accesPublic;

    @GetMapping
    public DossierReinscriptionDto dossier(@PathVariable String universite, @RequestHeader(MATRICULE) String matricule,
                                           @RequestHeader(CODE) String code) {
        return accesPublic.dans(universite, () -> service.dossier(matricule, code));
    }

    @PostMapping("/confirmer")
    public DossierReinscriptionDto confirmer(@PathVariable String universite, @RequestHeader(MATRICULE) String matricule,
                                             @RequestHeader(CODE) String code, @Valid @RequestBody CoordonneesDto dto) {
        return accesPublic.dans(universite, () -> service.confirmer(matricule, code, dto));
    }

    @GetMapping("/certificat")
    public ResponseEntity<byte[]> certificat(@PathVariable String universite, @RequestHeader(MATRICULE) String matricule,
                                             @RequestHeader(CODE) String code) {
        InscriptionUniversitaireService.Document document = accesPublic.dans(universite, () -> service.certificat(matricule, code));
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }
}
