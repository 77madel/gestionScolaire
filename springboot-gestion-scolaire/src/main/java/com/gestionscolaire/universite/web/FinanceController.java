package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.CanalReleve;
import com.gestionscolaire.universite.model.TypeRemise;
import com.gestionscolaire.universite.service.AdmissionService;
import com.gestionscolaire.universite.service.CaisseService;
import com.gestionscolaire.universite.service.ExportComptableService;
import com.gestionscolaire.universite.service.PaiementService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.RapprochementService;
import com.gestionscolaire.universite.service.ReglageFinanceService;
import com.gestionscolaire.universite.service.RelanceService;
import com.gestionscolaire.universite.service.RemiseService;
import com.gestionscolaire.universite.web.FinanceDtos.*;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionDto;
import com.gestionscolaire.universite.web.ScolariteDto.MotifDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Frais et paiements : versements, remises, caisses, rapprochement, relances et export (EF-FIN-01 à 12). */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class FinanceController {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final PaiementService paiements;
    private final RemiseService remises;
    private final CaisseService caisses;
    private final RapprochementService rapprochement;
    private final RelanceService relances;
    private final ExportComptableService export;
    private final ReglageFinanceService reglages;

    // --- Compte d'un étudiant ---

    @PostMapping("/inscriptions/{id}/versements")
    @ResponseStatus(HttpStatus.CREATED)
    public InscriptionDto verser(@PathVariable UUID id, @Valid @RequestBody VersementSaisieDto dto) {
        return paiements.verser(id, dto);
    }

    @PostMapping("/inscriptions/{id}/versements/{versementId}/annuler")
    public InscriptionDto annulerVersement(@PathVariable UUID id, @PathVariable UUID versementId, @Valid @RequestBody MotifDto dto) {
        return paiements.annuler(id, versementId, dto.motif());
    }

    @GetMapping("/inscriptions/{id}/versements/{versementId}/recu")
    public ResponseEntity<byte[]> recu(@PathVariable UUID id, @PathVariable UUID versementId) {
        return pdf(paiements.recu(id, versementId));
    }

    @GetMapping("/inscriptions/{id}/releve-compte")
    public ResponseEntity<byte[]> releveDeCompte(@PathVariable UUID id) {
        return pdf(paiements.releve(id));
    }

    @PostMapping("/inscriptions/{id}/avance")
    public InscriptionDto reporterAvance(@PathVariable UUID id) {
        return paiements.reporterAvance(id);
    }

    @PutMapping("/inscriptions/{id}/echeancier")
    public InscriptionDto fixerEcheancier(@PathVariable UUID id, @Valid @RequestBody EcheancierSaisieDto dto) {
        return paiements.fixerEcheancier(id, dto.echeances());
    }

    @DeleteMapping("/inscriptions/{id}/echeancier")
    public InscriptionDto rendreEcheancier(@PathVariable UUID id) {
        return paiements.fixerEcheancier(id, List.of());
    }

    // --- Bourses et remises ---

    @GetMapping("/finances/remises")
    public List<RemiseDto> remises(@RequestParam UUID annee) {
        return remises.lister(annee);
    }

    @PostMapping("/finances/remises")
    @ResponseStatus(HttpStatus.CREATED)
    public RemiseDto saisirRemise(@RequestParam UUID inscription, @RequestParam TypeRemise type, @RequestParam(required = false) Integer pourcentage,
                                  @RequestParam(required = false) Long montant, @RequestParam(required = false) String organisme, @RequestParam String motif,
                                  @RequestParam(required = false) MultipartFile decision) {
        return remises.saisir(inscription, type, pourcentage, montant, organisme, motif, decision);
    }

    @PostMapping("/finances/remises/{id}/valider")
    public RemiseDto validerRemise(@PathVariable UUID id) {
        return remises.decider(id, true, null);
    }

    @PostMapping("/finances/remises/{id}/refuser")
    public RemiseDto refuserRemise(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return remises.decider(id, false, dto.motif());
    }

    @PostMapping("/finances/remises/{id}/annuler")
    public RemiseDto annulerRemise(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return remises.annuler(id, dto.motif());
    }

    @GetMapping("/finances/remises/{id}/decision")
    public ResponseEntity<byte[]> decision(@PathVariable UUID id) {
        AdmissionService.Fichier f = remises.decision(id);
        return Telechargement.reponse(f.nom(), MediaTypeFactory.getMediaType(f.chemin()).orElse(MediaType.APPLICATION_OCTET_STREAM), f.contenu());
    }

    // --- Caisse ---

    @GetMapping("/finances/caisse")
    public MaCaisseDto maCaisse() {
        return caisses.mienne();
    }

    @PostMapping("/finances/caisse")
    @ResponseStatus(HttpStatus.CREATED)
    public MaCaisseDto ouvrirCaisse(@Valid @RequestBody OuvertureCaisseDto dto) {
        return caisses.ouvrir(dto.fond());
    }

    @GetMapping("/finances/caisses")
    public List<CaisseDto> caisses(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return caisses.lister(debut, fin);
    }

    @GetMapping("/finances/caisses/{id}")
    public CaisseDetailDto caisse(@PathVariable UUID id) {
        return caisses.detail(id);
    }

    @PostMapping("/finances/caisses/{id}/fermer")
    public CaisseDetailDto fermerCaisse(@PathVariable UUID id, @Valid @RequestBody FermetureCaisseDto dto) {
        return caisses.fermer(id, dto);
    }

    @GetMapping("/finances/caisses/{id}/pdf")
    public ResponseEntity<byte[]> etatDeCaisse(@PathVariable UUID id) {
        return pdf(caisses.etat(id));
    }

    // --- Rapprochement mobile et bancaire ---

    @GetMapping("/finances/mobiles")
    public RapprochementDto rapprochement(@RequestParam(defaultValue = "MOBILE") CanalReleve canal) {
        return rapprochement.rapprocher(canal);
    }

    @GetMapping("/finances/mobiles/modele")
    public ResponseEntity<byte[]> modeleReleve(@RequestParam(defaultValue = "MOBILE") CanalReleve canal) {
        return Telechargement.reponse("modele-releve-" + canal.name().toLowerCase() + ".xlsx", Telechargement.EXCEL, rapprochement.modele(canal));
    }

    @PostMapping("/finances/mobiles")
    public ImportMobileDto importerReleve(@RequestParam MultipartFile fichier, @RequestParam(defaultValue = "MOBILE") CanalReleve canal) {
        return rapprochement.importer(canal, fichier);
    }

    @PostMapping("/finances/mobiles/{id}/attribuer")
    public RapprochementDto attribuer(@PathVariable UUID id, @Valid @RequestBody AttributionDto dto) {
        return rapprochement.attribuer(id, dto.matricule());
    }

    @PostMapping("/finances/mobiles/attribuer")
    public RapprochementDto attribuerReconnus(@RequestParam(defaultValue = "MOBILE") CanalReleve canal) {
        return rapprochement.attribuerReconnus(canal);
    }

    @PostMapping("/finances/mobiles/{id}/ecarter")
    public RapprochementDto ecarter(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return rapprochement.ecarter(id, dto.motif());
    }

    @PostMapping("/finances/mobiles/{id}/reprendre")
    public RapprochementDto reprendre(@PathVariable UUID id) {
        return rapprochement.ecarter(id, null);
    }

    // --- Situation et relances ---

    @GetMapping("/finances/situation")
    public SituationFinanciereDto situation(@RequestParam UUID annee, @RequestParam(required = false) String recherche, @RequestParam(required = false) UUID formation,
                                            @RequestParam(defaultValue = "TOUS") FiltreSituation filtre, @RequestParam(defaultValue = "0") int page) {
        return relances.situation(annee, recherche, formation, filtre, page);
    }

    @GetMapping("/finances/situation/export")
    public ResponseEntity<byte[]> exporterSituation(@RequestParam UUID annee, @RequestParam(defaultValue = "false") boolean retards) {
        PlanningService.Document d = relances.exporter(annee, retards);
        return Telechargement.reponse(d.nom(), Telechargement.EXCEL, d.contenu());
    }

    @PostMapping("/finances/relances")
    public RelanceResultatDto relancer(@Valid @RequestBody RelanceSaisieDto dto) {
        return relances.relancer(dto.inscriptionIds());
    }

    // --- Export comptable ---

    @GetMapping("/finances/encaissements")
    public EncaissementsDto encaissements(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return export.encaissements(debut, fin);
    }

    @GetMapping("/finances/encaissements/export")
    public ResponseEntity<byte[]> exporterEcritures(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin, @RequestParam(defaultValue = "false") boolean csv) {
        PlanningService.Document d = export.exporter(debut, fin, csv);
        return Telechargement.reponse(d.nom(), csv ? CSV : Telechargement.EXCEL, d.contenu());
    }

    // --- Réglages ---

    @GetMapping("/finances/reglage")
    public ReglageFinanceDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/finances/reglage")
    public ReglageFinanceDto regler(@Valid @RequestBody ReglageFinanceDto dto) {
        return reglages.regler(dto);
    }

    @GetMapping("/finances/tranches")
    public List<TrancheDto> tranches(@RequestParam UUID annee) {
        return reglages.tranches(annee);
    }

    @PutMapping("/finances/tranches")
    public List<TrancheDto> reglerTranches(@RequestParam UUID annee, @Valid @RequestBody TranchesDto dto) {
        return reglages.reglerTranches(annee, dto.tranches());
    }

    // --- Espace de l'étudiant ---

    @GetMapping("/mes-paiements")
    public List<MonCompteDto> mesPaiements() {
        return paiements.miens();
    }

    @GetMapping("/mes-paiements/{id}/{versementId}/recu")
    public ResponseEntity<byte[]> monRecu(@PathVariable UUID id, @PathVariable UUID versementId) {
        return pdf(paiements.monRecu(id, versementId));
    }

    private static ResponseEntity<byte[]> pdf(PlanningService.Document d) {
        return Telechargement.reponse(d.nom(), MediaType.APPLICATION_PDF, d.contenu());
    }
}
