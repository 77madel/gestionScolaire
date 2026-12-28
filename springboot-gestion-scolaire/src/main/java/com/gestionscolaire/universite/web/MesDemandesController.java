package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.DemandeService;
import com.gestionscolaire.universite.web.DemandeDtos.DemandeDto;
import com.gestionscolaire.universite.web.DemandeDtos.DemandeSaisieDto;
import com.gestionscolaire.universite.web.DemandeDtos.MesDemandesDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/** Demandes et réclamations de l'étudiant connecté. */
@RestController
@RequestMapping("/api/universite/mes-demandes")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MesDemandesController {

    private final DemandeService demandes;

    @GetMapping
    public MesDemandesDto miennes() {
        return demandes.miennes();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DemandeDto deposer(@Valid @ModelAttribute DemandeSaisieDto dto, @RequestParam(required = false) MultipartFile fichier) {
        return demandes.deposer(dto, fichier);
    }

    @PostMapping("/{id}/retirer")
    public DemandeDto retirer(@PathVariable UUID id) {
        return demandes.retirer(id);
    }

    @GetMapping("/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return PresenceController.reponse(demandes.monFichier(id, false));
    }

    @GetMapping("/{id}/reponse")
    public ResponseEntity<byte[]> reponse(@PathVariable UUID id) {
        return PresenceController.reponse(demandes.monFichier(id, true));
    }
}
