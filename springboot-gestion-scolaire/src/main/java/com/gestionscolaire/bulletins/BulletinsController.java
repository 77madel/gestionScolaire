package com.gestionscolaire.bulletins;

import com.gestionscolaire.dto.BulletinsDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Bulletins, du côté de l'école. Les familles passent par /api/espace-eleve/bulletins. */
@RestController
@RequestMapping("/api/bulletins")
@RequiredArgsConstructor
public class BulletinsController {

    private final BulletinsService service;
    private final RemiseBulletins remise;

    @GetMapping("/avancement")
    public List<AvancementDto> avancement(@RequestParam UUID periodeId) {
        return service.avancement(periodeId);
    }

    @GetMapping("/classe")
    public ClasseBulletinsDto classe(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return service.classe(classeId, periodeId);
    }

    @GetMapping("/eleve/{eleveId}")
    public List<HistoriqueBulletinDto> eleve(@PathVariable UUID eleveId) {
        return service.historique(eleveId);
    }

    @GetMapping("/{id}/lignes")
    public List<LigneBulletinDto> lignes(@PathVariable UUID id) {
        return service.lignes(id);
    }

    @PostMapping("/calculer")
    public NombreDto calculer(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return new NombreDto(service.calculer(classeId, periodeId));
    }

    /** Une classe en erreur n'arrête pas les autres : chacune a sa transaction. */
    @PostMapping("/calculer-niveau")
    public List<CalculNiveauDto> calculerNiveau(@RequestParam UUID niveauId, @RequestParam UUID periodeId) {
        List<CalculNiveauDto> resultats = new ArrayList<>();
        for (UUID classe : service.classesDuNiveau(niveauId, periodeId)) {
            try {
                resultats.add(new CalculNiveauDto(classe, service.nomDeClasse(classe), service.calculer(classe, periodeId), null));
            } catch (RegleGestionException e) {
                resultats.add(new CalculNiveauDto(classe, service.nomDeClasse(classe), 0, e.getMessage()));
            }
        }
        return resultats;
    }

    @PostMapping("/controler")
    public NombreDto controler(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return new NombreDto(service.controler(classeId, periodeId));
    }

    @PostMapping("/publier")
    public PublicationFaiteDto publier(@Valid @RequestBody PublicationDto dto) {
        return service.publier(dto);
    }

    @PostMapping("/{id}/nouvelle-version")
    @ResponseStatus(HttpStatus.CREATED)
    public void nouvelleVersion(@PathVariable UUID id) {
        service.nouvelleVersion(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        service.supprimer(id);
    }

    // --- Appréciations ---

    @GetMapping("/appreciations")
    public List<AppreciationDto> appreciations(@RequestParam UUID classeId, @RequestParam UUID periodeId, @RequestParam UUID matiereId) {
        return service.appreciations(classeId, periodeId, matiereId);
    }

    @PutMapping("/appreciations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ecrireAppreciations(@Valid @RequestBody AppreciationsSaisieDto dto) {
        service.ecrireAppreciations(dto);
    }

    @PutMapping("/{id}/conseil")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void conseil(@PathVariable UUID id, @Valid @RequestBody ConseilDto dto) {
        service.ecrireConseil(id, dto);
    }

    // --- Impression ---

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return document(service.pdf(id), "bulletin");
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> lot(@RequestParam UUID classeId, @RequestParam UUID periodeId, @RequestParam(required = false) List<UUID> eleves) {
        return document(service.lot(classeId, periodeId, eleves), "bulletins");
    }

    static ResponseEntity<byte[]> document(byte[] pdf, String nom) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header("Content-Disposition", "inline; filename=\"" + nom + ".pdf\"").body(pdf);
    }

    // --- Réglages ---

    @GetMapping("/reglages")
    public ReglagesBulletinDto reglages() {
        return service.reglages();
    }

    @PutMapping("/reglages")
    public ReglagesBulletinDto regler(@Valid @RequestBody ReglagesBulletinDto dto) {
        return service.regler(dto);
    }

    // --- Remise aux familles : la direction seule, car on y voit qui n'a pas payé (règle 27) ---

    @GetMapping("/envois")
    public List<EnvoiBulletinDto> envois(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return remise.envois(classeId, periodeId);
    }

    @PostMapping("/envois/relancer")
    public NombreDto relancer(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return new NombreDto(remise.relancer(classeId, periodeId));
    }

    @PostMapping("/envois/papier")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void papier(@Valid @RequestBody RemisePapierDto dto) {
        remise.remisSurPapier(dto);
    }

    @GetMapping("/envois/emargement")
    public ResponseEntity<byte[]> emargement(@RequestParam UUID classeId, @RequestParam UUID periodeId, @RequestParam(defaultValue = "false") boolean tous) {
        return document(remise.emargement(classeId, periodeId, tous), "remise-des-bulletins");
    }

    @GetMapping("/retenus")
    public List<RetenuDto> retenus() {
        return remise.retenus();
    }

    @PostMapping("/{id}/liberer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void liberer(@PathVariable UUID id, @Valid @RequestBody LiberationDto dto) {
        remise.liberer(id, dto.motif());
    }
}
