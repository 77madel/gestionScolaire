package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.StatistiqueFinanciereDto;
import com.gestionscolaire.web.Telechargement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Frais des élèves. Une famille ne voit que ses enfants ; un élève et un enseignant ne voient rien (règle 27). */
@RestController
@RequestMapping("/api/paiements-scolarite")
@RequiredArgsConstructor
public class PaiementScolariteController {

    private static final String PERSONNEL = "@roles.un('ADMINISTRATEUR','SECRETARIAT')";
    private static final String DIRECTION = "hasRole('ADMINISTRATEUR')";
    private static final String OU_PARENT = PERSONNEL + " or hasRole('PARENT') and ";

    private final EncaissementService service;
    private final VueFrais vue;
    private final ComptesScolarite comptes;
    private final ReglageFraisService reglageService;

    // --- Un élève ---

    @GetMapping("/{id}")
    @PreAuthorize(OU_PARENT + "@securityService.isSelfOrChildPaiement(#id, authentication)")
    public RecuDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @GetMapping
    @PreAuthorize(OU_PARENT + "@securityService.isSelfOrChild(#eleveId, authentication)")
    public List<RecuDto> deLEleve(@RequestParam UUID eleveId, @RequestParam UUID anneeScolaireId) {
        return service.deLEleve(eleveId, anneeScolaireId);
    }

    @GetMapping("/situation")
    @PreAuthorize(OU_PARENT + "@securityService.isSelfOrChild(#eleveId, authentication)")
    public SituationPaiementDto situation(@RequestParam UUID eleveId, @RequestParam UUID anneeScolaireId) {
        return comptes.situation(eleveId, anneeScolaireId);
    }

    @GetMapping("/{id}/recu/pdf")
    @PreAuthorize(OU_PARENT + "@securityService.isSelfOrChildPaiement(#id, authentication)")
    public ResponseEntity<byte[]> recu(@PathVariable UUID id, Authentication connecte) {
        EncaissementService.Document recu = service.recu(id, connecte.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_PARENT")));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header("Content-Disposition", "inline; filename=\"" + recu.nom() + "\"").body(recu.contenu());
    }

    @GetMapping("/recherche")
    @PreAuthorize(PERSONNEL)
    public List<RecuDto> chercher(@RequestParam String numero) {
        return service.chercher(numero);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecuDto encaisser(@Valid @RequestBody EncaissementDto dto) {
        return service.encaisser(dto);
    }

    @PostMapping("/{id}/annulation")
    public RecuDto demanderAnnulation(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return service.demanderAnnulation(id, dto.motif());
    }

    // --- Toute l'école ---

    @GetMapping("/comptes")
    @PreAuthorize(PERSONNEL)
    public List<LigneCompteDto> comptes(@RequestParam UUID anneeScolaireId) {
        return vue.comptes(anneeScolaireId);
    }

    @GetMapping("/impayes/excel")
    @PreAuthorize(PERSONNEL)
    public ResponseEntity<byte[]> impayes(@RequestParam UUID anneeScolaireId, @RequestParam(required = false) UUID classeId) {
        return Telechargement.reponse("impayes.xlsx", Telechargement.EXCEL, vue.impayes(anneeScolaireId, classeId));
    }

    @GetMapping("/statistiques")
    @PreAuthorize(PERSONNEL)
    public StatistiqueFinanciereDto statistiques(@RequestParam UUID anneeScolaireId) {
        return vue.statistiques(anneeScolaireId);
    }

    @GetMapping("/ecritures")
    @PreAuthorize(PERSONNEL)
    public ResponseEntity<byte[]> ecritures(@RequestParam LocalDate debut, @RequestParam LocalDate fin, @RequestParam(defaultValue = "false") boolean csv) {
        return Telechargement.reponse("ecritures-" + debut + "-" + fin + (csv ? ".csv" : ".xlsx"), csv ? MediaType.parseMediaType("text/csv;charset=UTF-8") : Telechargement.EXCEL,
                vue.ecritures(debut, fin, csv));
    }

    // --- Direction ---

    @GetMapping("/a-decider")
    @PreAuthorize(DIRECTION)
    public ADeciderDto aDecider() {
        return service.aDecider();
    }

    @PostMapping("/{id}/annulation/accepter")
    public RecuDto accepterAnnulation(@PathVariable UUID id) {
        return service.accepterAnnulation(id);
    }

    @PostMapping("/{id}/annulation/refuser")
    public RecuDto refuserAnnulation(@PathVariable UUID id) {
        return service.refuserAnnulation(id);
    }

    @PostMapping("/{id}/remboursement")
    @PreAuthorize(DIRECTION)
    public RecuDto rembourser(@PathVariable UUID id, @Valid @RequestBody RemboursementDto dto) {
        return service.rembourser(id, dto);
    }

    @PutMapping("/echeancier/{inscriptionId}")
    @PreAuthorize(DIRECTION)
    public SituationPaiementDto convenir(@PathVariable UUID inscriptionId, @Valid @RequestBody EcheancierDto dto) {
        return service.convenir(inscriptionId, dto.tranches());
    }

    @DeleteMapping("/echeancier/{inscriptionId}")
    @PreAuthorize(DIRECTION)
    public SituationPaiementDto rendreLEcheancierDeLaClasse(@PathVariable UUID inscriptionId) {
        return service.convenir(inscriptionId, List.of());
    }

    @PutMapping("/rappels/{inscriptionId}")
    @PreAuthorize(PERSONNEL)
    public SituationPaiementDto suspendreLesRappels(@PathVariable UUID inscriptionId, @RequestParam boolean suspendus) {
        return service.suspendreLesRappels(inscriptionId, suspendus);
    }

    @GetMapping("/reglages")
    @PreAuthorize(PERSONNEL)
    public ReglageFraisDto reglages() {
        return reglageService.lire();
    }

    @PutMapping("/reglages")
    @PreAuthorize(PERSONNEL)
    public ReglageFraisDto regler(@Valid @RequestBody ReglageFraisDto dto) {
        return reglageService.enregistrer(dto);
    }
}
