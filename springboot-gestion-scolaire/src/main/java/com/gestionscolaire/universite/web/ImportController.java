package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.TypeImport;
import com.gestionscolaire.universite.service.ImportService;
import com.gestionscolaire.universite.web.ImportDto.LotDto;
import com.gestionscolaire.universite.web.ImportDto.RapportDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Import de classeurs : valider=false contrôle sans rien écrire, valider=true écrit les lignes acceptées. */
@RestController
@RequestMapping("/api/universite/imports")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class ImportController {

    private final ImportService importService;

    @GetMapping("/modeles/{type}")
    public ResponseEntity<byte[]> modele(@PathVariable TypeImport type) {
        return Telechargement.reponse("modele-" + type.name().toLowerCase() + ".xlsx", Telechargement.EXCEL, importService.modele(type));
    }

    @PostMapping(value = "/candidats", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RapportDto candidats(@RequestParam UUID campagne, @RequestParam(defaultValue = "false") boolean valider,
                                @RequestParam("fichier") MultipartFile fichier) {
        return importService.candidats(campagne, fichier, valider);
    }

    @PostMapping(value = "/inscriptions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RapportDto inscriptions(@RequestParam UUID annee, @RequestParam(defaultValue = "false") boolean valider,
                                   @RequestParam("fichier") MultipartFile fichier) {
        return importService.inscriptions(annee, fichier, valider);
    }

    @GetMapping("/candidats")
    public List<LotDto> lotsDeLaCampagne(@RequestParam UUID campagne) {
        return importService.lotsDeLaCampagne(campagne);
    }

    @GetMapping("/inscriptions")
    public List<LotDto> lotsDInscriptions(@RequestParam UUID annee) {
        return importService.lotsDInscriptions(annee);
    }

    @PostMapping("/{id}/annuler")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annuler(@PathVariable UUID id) {
        importService.annuler(id);
    }
}
