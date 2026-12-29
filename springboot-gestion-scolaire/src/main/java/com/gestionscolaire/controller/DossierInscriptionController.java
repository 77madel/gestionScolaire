package com.gestionscolaire.controller;

import com.gestionscolaire.dto.DossierDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.service.DossierInscriptionService;
import com.gestionscolaire.service.DossierInscriptionService.Etape;
import com.gestionscolaire.service.InscriptionService;
import com.gestionscolaire.service.ReglageInscriptionService;
import com.gestionscolaire.service.RelancePiecesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** File « Inscriptions à valider » : le secrétariat saisit et complète, seule la direction décide. */
@RestController
@RequestMapping("/api/inscriptions")
@PreAuthorize("hasAnyRole('ADMINISTRATEUR','SECRETARIAT')")
@RequiredArgsConstructor
public class DossierInscriptionController {

    private static final String DIRECTION = "hasRole('ADMINISTRATEUR')";

    private final DossierInscriptionService dossiers;
    private final InscriptionService inscriptions;
    private final RelancePiecesService relances;
    private final ReglageInscriptionService reglages;

    @GetMapping("/dossiers")
    public Page<DossierDto> lister(@RequestParam(defaultValue = "A_VALIDER") Etape etape, @RequestParam(required = false) UUID classeId, @RequestParam(defaultValue = "0") int page) {
        return dossiers.lister(etape, classeId, page);
    }

    @GetMapping("/dossiers/compteurs")
    public CompteursDto compteurs() {
        return dossiers.compteurs();
    }

    @GetMapping("/{id}/dossier")
    public DossierDto dossier(@PathVariable UUID id) {
        return dossiers.dossier(id);
    }

    /** Chaque dossier est validé pour lui-même : ceux qui demandent un regard sont rendus avec la raison. */
    @PostMapping("/valider-lot")
    @PreAuthorize(DIRECTION)
    public ResultatLotDto validerLot(@Valid @RequestBody LotDto dto) {
        int valides = 0;
        List<EcarteDto> ecartes = new ArrayList<>();
        for (UUID id : dto.ids().stream().distinct().toList()) {
            try {
                dossiers.validerSansReserve(id);
                valides++;
            } catch (RegleGestionException | ResourceNotFoundException e) {
                var eleve = inscriptions.findById(id).getEleve();
                ecartes.add(new EcarteDto(id, eleve.getPrenom() + " " + eleve.getNom(), e.getMessage()));
            }
        }
        return new ResultatLotDto(valides, ecartes);
    }

    @PostMapping("/{id}/provisoire")
    @PreAuthorize(DIRECTION)
    public DossierDto accepterProvisoirement(@PathVariable UUID id, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jusquAu,
                                             @RequestParam(required = false) String motif) {
        dossiers.accepterProvisoirement(id, jusquAu, motif);
        return dossiers.dossier(id);
    }

    @PostMapping("/{id}/correction")
    @PreAuthorize(DIRECTION)
    public DossierDto demanderCorrection(@PathVariable UUID id, @RequestParam String motif) {
        dossiers.demanderCorrection(id, motif);
        return dossiers.dossier(id);
    }

    /** Le secrétariat a complété ou corrigé le dossier. */
    @PostMapping("/{id}/soumettre")
    public DossierDto soumettre(@PathVariable UUID id) {
        inscriptions.soumettreDeNouveau(id);
        dossiers.annoncerAttente();
        return dossiers.dossier(id);
    }

    @PostMapping("/{id}/rappel-pieces")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rappelerPieces(@PathVariable UUID id) {
        relances.relancer(id);
    }

    @GetMapping("/reglages")
    public ReglageInscriptionDto reglages() {
        return reglages.lire();
    }

    @PutMapping("/reglages")
    @PreAuthorize(DIRECTION)
    public ReglageInscriptionDto regler(@Valid @RequestBody ReglageInscriptionDto dto) {
        return reglages.enregistrer(dto);
    }
}
