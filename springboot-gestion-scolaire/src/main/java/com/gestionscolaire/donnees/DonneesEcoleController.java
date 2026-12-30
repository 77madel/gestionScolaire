package com.gestionscolaire.donnees;

import com.gestionscolaire.documents.DocumentsScolairesService;
import com.gestionscolaire.dto.DonneesEcoleDtos.*;
import com.gestionscolaire.model.enums.TypeDonneeConservee;
import com.gestionscolaire.service.AdressePublique;
import com.gestionscolaire.service.PreinscriptionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Protection des données : la direction, la famille, et la page publique. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DonneesEcoleController {

    private final DemandesDonnees demandes;
    private final IncidentsDonnees incidents;
    private final ConservationDonnees conservation;
    private final InformationDonnees information;
    private final AdressePublique adresse;

    @GetMapping("/public/donnees-ecole/{ecole}")
    public PageDonneesDto page(@PathVariable String ecole) {
        return PreinscriptionService.dans(adresse, ecole, information::page);
    }

    // --- Famille ---

    @GetMapping("/espace-eleve/donnees/{eleveId}")
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public List<DemandeDonneesDto> lesMiennes(@PathVariable UUID eleveId) {
        return demandes.lesMiennes(eleveId);
    }

    @PostMapping("/espace-eleve/donnees/{eleveId}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public void demander(@PathVariable UUID eleveId, @Valid @RequestBody DemandeDonneesSaisieDto dto) {
        demandes.demander(eleveId, dto);
    }

    @GetMapping("/espace-eleve/donnees/{eleveId}/{id}/dossier")
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public ResponseEntity<byte[]> dossier(@PathVariable UUID eleveId, @PathVariable UUID id) {
        DocumentsScolairesService.Fichier f = demandes.dossier(eleveId, id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/zip")).header("Content-Disposition", "attachment; filename=\"" + f.nom() + "\"").body(f.contenu());
    }

    // --- Direction ---

    @GetMapping("/donnees-ecole/demandes")
    public DemandesDonneesDto demandes() {
        return demandes.lister();
    }

    @PostMapping("/donnees-ecole/demandes")
    @ResponseStatus(HttpStatus.CREATED)
    public void papier(@Valid @RequestBody DemandePapierDto dto) {
        demandes.enregistrerPapier(dto);
    }

    @PostMapping("/donnees-ecole/demandes/{id}/reponse")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void repondre(@PathVariable UUID id, @Valid @RequestBody ReponseDonneesDto dto) {
        demandes.repondre(id, dto);
    }

    @GetMapping("/donnees-ecole/incidents")
    public List<IncidentDonneesDto> incidents() {
        return incidents.lister();
    }

    @PostMapping("/donnees-ecole/incidents")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID incident(@Valid @RequestBody IncidentDonneesDto dto) {
        return incidents.enregistrer(null, dto);
    }

    @PutMapping("/donnees-ecole/incidents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void incident(@PathVariable UUID id, @Valid @RequestBody IncidentDonneesDto dto) {
        incidents.enregistrer(id, dto);
    }

    @GetMapping("/donnees-ecole/durees")
    public List<DureeDto> durees() {
        return conservation.lister();
    }

    @GetMapping("/donnees-ecole/durees/{type}")
    public long compter(@PathVariable TypeDonneeConservee type, @RequestParam @Min(3) @Max(120) int mois) {
        return conservation.compter(type, mois);
    }

    @PutMapping("/donnees-ecole/durees/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void regler(@PathVariable TypeDonneeConservee type, @Valid @RequestBody DureeSaisieDto dto) {
        conservation.regler(type, dto.mois());
    }

    @GetMapping("/donnees-ecole/information")
    public InfoDonneesDto information() {
        return information.lire();
    }

    @PutMapping("/donnees-ecole/information")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void informer(@Valid @RequestBody InfoDonneesDto dto) {
        information.regler(dto);
    }
}
