package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.DemandeService;
import com.gestionscolaire.universite.service.ReglageDemandeService;
import com.gestionscolaire.universite.web.DemandeDtos.AvisSaisieDto;
import com.gestionscolaire.universite.web.DemandeDtos.DemandeDto;
import com.gestionscolaire.universite.web.DemandeDtos.ReglageDemandeDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Demandes d'étudiants reçues par les services, et leurs réglages. */
@RestController
@RequestMapping("/api/universite/demandes")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class DemandeController {

    private final DemandeService demandes;
    private final ReglageDemandeService reglages;

    @GetMapping
    public List<DemandeDto> lister() {
        return demandes.lister();
    }

    @PostMapping("/{id}/prendre")
    public DemandeDto prendre(@PathVariable UUID id) {
        return demandes.prendreEnCharge(id);
    }

    @PostMapping("/{id}/avis")
    public DemandeDto donnerAvis(@PathVariable UUID id, @Valid @RequestBody AvisSaisieDto dto) {
        return demandes.donnerAvis(id, dto);
    }

    @PostMapping("/{id}/decision")
    public DemandeDto decider(@PathVariable UUID id, @RequestParam boolean acceptee, @RequestParam(required = false) String reponse,
                              @RequestParam(required = false) MultipartFile fichier) {
        return demandes.decider(id, acceptee, reponse, fichier);
    }

    @GetMapping("/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return PresenceController.reponse(demandes.fichier(id, false));
    }

    @GetMapping("/{id}/reponse")
    public ResponseEntity<byte[]> reponse(@PathVariable UUID id) {
        return PresenceController.reponse(demandes.fichier(id, true));
    }

    @GetMapping("/reglage")
    public ReglageDemandeDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/reglage")
    public ReglageDemandeDto regler(@Valid @RequestBody ReglageDemandeDto dto) {
        return reglages.regler(dto);
    }
}
