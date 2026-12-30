package com.gestionscolaire.pilotage;

import com.gestionscolaire.bulletins.StatistiquesNotes;
import com.gestionscolaire.dto.PilotageEcoleDtos.*;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tableau de la direction, statistiques et états d'une école. */
@RestController
@RequestMapping("/api/pilotage")
@RequiredArgsConstructor
public class PilotageEcoleController {

    private static final MediaType EXCEL = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final TableauDirection tableau;
    private final StatistiquesNotes resultats;
    private final AnneesComparees annees;
    private final DemandesEtat etats;
    private final SyntheseSemaine synthese;
    private final EtablissementRepository etablissementRepository;

    @GetMapping("/tableau")
    public TableauDirectionDto tableau() {
        return tableau.lire();
    }

    @GetMapping("/synthese")
    public ResponseEntity<byte[]> synthese() {
        return pdf("synthese-semaine", synthese.pdf());
    }

    @GetMapping("/reglages")
    public ReglagePilotageDto reglages() {
        return synthese.reglage();
    }

    @PutMapping("/reglages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void regler(@Valid @RequestBody ReglagePilotageDto dto) {
        synthese.regler(dto);
    }

    // --- Résultats ---

    @GetMapping("/resultats")
    public ResultatsPeriodeDto resultats(@RequestParam UUID periodeId) {
        return resultats.lire(periodeId);
    }

    @GetMapping("/resultats/pdf")
    public ResponseEntity<byte[]> resultatsPdf(@RequestParam UUID periodeId) {
        return pdf("resultats", FichiersPilotage.pdf(etablissementRepository.findById(TenantContext.get()).orElseThrow().getNom(), resultats.lire(periodeId)));
    }

    @GetMapping("/resultats/excel")
    public ResponseEntity<byte[]> resultatsExcel(@RequestParam UUID periodeId) {
        return excel("resultats", FichiersPilotage.excel(resultats.lire(periodeId)));
    }

    @GetMapping("/annees")
    public List<AnneeResultatsDto> annees() {
        return annees.lire();
    }

    @GetMapping("/annees/excel")
    public ResponseEntity<byte[]> anneesExcel() {
        return excel("annees", FichiersPilotage.excel(annees.lire()));
    }

    // --- États pour l'administration ---

    @GetMapping("/etats")
    public List<EtatDemandeDto> etats() {
        return etats.lister();
    }

    @PostMapping("/etats")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID demander(@Valid @RequestBody EtatDemandeSaisieDto dto) {
        return etats.demander(dto);
    }

    @PostMapping("/etats/{id}/transmettre")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transmettre(@PathVariable UUID id, @Valid @RequestBody TransmissionDto dto) {
        etats.transmettre(id, dto);
    }

    @DeleteMapping("/etats/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        etats.supprimer(id);
    }

    @GetMapping("/etats/apercu")
    public EtatStatistiqueDto apercu(@RequestParam UUID anneeId, @RequestParam LocalDate au) {
        return etats.apercu(anneeId, au);
    }

    @GetMapping("/etats/apercu/pdf")
    public ResponseEntity<byte[]> apercuPdf(@RequestParam UUID anneeId, @RequestParam LocalDate au) {
        return pdf("etat-" + au, FichiersPilotage.pdf(etats.apercu(anneeId, au)));
    }

    @GetMapping("/etats/apercu/excel")
    public ResponseEntity<byte[]> apercuExcel(@RequestParam UUID anneeId, @RequestParam LocalDate au) {
        return excel("etat-" + au, FichiersPilotage.excel(etats.apercu(anneeId, au)));
    }

    @GetMapping("/etats/{id}")
    public EtatStatistiqueDto etat(@PathVariable UUID id) {
        return etats.lire(id);
    }

    @GetMapping("/etats/{id}/pdf")
    public ResponseEntity<byte[]> etatPdf(@PathVariable UUID id) {
        return pdf("etat", FichiersPilotage.pdf(etats.lire(id)));
    }

    @GetMapping("/etats/{id}/excel")
    public ResponseEntity<byte[]> etatExcel(@PathVariable UUID id) {
        return excel("etat", FichiersPilotage.excel(etats.lire(id)));
    }

    private static ResponseEntity<byte[]> pdf(String nom, byte[] contenu) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header("Content-Disposition", "inline; filename=\"" + nom + ".pdf\"").body(contenu);
    }

    private static ResponseEntity<byte[]> excel(String nom, byte[] contenu) {
        return ResponseEntity.ok().contentType(EXCEL).header("Content-Disposition", "attachment; filename=\"" + nom + ".xlsx\"").body(contenu);
    }
}
