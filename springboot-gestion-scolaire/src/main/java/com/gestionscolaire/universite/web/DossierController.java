package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.ArchiveService;
import com.gestionscolaire.universite.service.DossierService;
import com.gestionscolaire.universite.service.DoublonService;
import com.gestionscolaire.universite.service.PieceEtudiantService;
import com.gestionscolaire.universite.service.SanctionService;
import com.gestionscolaire.universite.web.DossierDtos.ArchivageDto;
import com.gestionscolaire.universite.web.DossierDtos.ArchivesDto;
import com.gestionscolaire.universite.web.DossierDtos.CompteSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.ContactsSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.DocumentDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.DossierDto;
import com.gestionscolaire.universite.web.DossierDtos.DoublonsDto;
import com.gestionscolaire.universite.web.DossierDtos.FusionDto;
import com.gestionscolaire.universite.web.DossierDtos.FusionSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.IdentiteSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.ModificationDto;
import com.gestionscolaire.universite.web.DossierDtos.MotifDto;
import com.gestionscolaire.universite.web.DossierDtos.PageDossiersDto;
import com.gestionscolaire.universite.web.DossierDtos.PieceARenouvelerDto;
import com.gestionscolaire.universite.web.DossierDtos.PieceDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.ReglageDossierDto;
import com.gestionscolaire.universite.web.DossierDtos.SanctionDto;
import com.gestionscolaire.universite.web.DossierDtos.SanctionSaisieDto;
import com.gestionscolaire.universite.web.DossierDtos.ValiditeDto;
import com.gestionscolaire.universite.web.FinanceDtos.MonCompteDto;
import com.gestionscolaire.universite.web.JuryDtos.MonResultatDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Dossier de l'étudiant : identité, pièces, sanctions, doublons et archivage (EF-DOS-01, 02, 07 à 10). */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class DossierController {

    private final DossierService dossiers;
    private final PieceEtudiantService pieces;
    private final SanctionService sanctions;
    private final DoublonService doublons;
    private final ArchiveService archives;

    // --- Dossier ---

    /** etat : PRESENT, SUSPENDU, SORTI ou ARCHIVE ; tous sauf les archivés à défaut. */
    @GetMapping("/dossiers")
    public PageDossiersDto chercher(@RequestParam(required = false) String q, @RequestParam(required = false) String etat, @RequestParam(defaultValue = "0") int page) {
        return dossiers.chercher(q, etat, page);
    }

    @GetMapping("/dossiers/{id}")
    public DossierDto dossier(@PathVariable UUID id) {
        return dossiers.lire(id);
    }

    @GetMapping("/dossiers/{id}/resultats")
    public List<MonResultatDto> resultats(@PathVariable UUID id) {
        return dossiers.resultats(id);
    }

    @GetMapping("/dossiers/{id}/paiements")
    public List<MonCompteDto> paiements(@PathVariable UUID id) {
        return dossiers.paiements(id);
    }

    @GetMapping("/dossiers/{id}/documents")
    public List<DocumentDossierDto> documents(@PathVariable UUID id) {
        return dossiers.documents(id);
    }

    @GetMapping("/dossiers/{id}/historique")
    public List<ModificationDto> historique(@PathVariable UUID id) {
        return dossiers.historique(id);
    }

    @PutMapping("/dossiers/{id}/identite")
    public DossierDto corriger(@PathVariable UUID id, @Valid @RequestBody IdentiteSaisieDto dto) {
        return dossiers.corriger(id, dto);
    }

    @PutMapping("/dossiers/{id}/contacts")
    public DossierDto changerContacts(@PathVariable UUID id, @Valid @RequestBody ContactsSaisieDto dto) {
        return dossiers.changerContacts(id, dto);
    }

    @PostMapping("/dossiers/{id}/compte")
    public DossierDto ouvrirCompte(@PathVariable UUID id, @Valid @RequestBody CompteSaisieDto dto) {
        return dossiers.ouvrirCompte(id, dto.email());
    }

    @GetMapping("/reglage-dossiers")
    public ReglageDossierDto reglage() {
        return dossiers.reglage();
    }

    @PutMapping("/reglage-dossiers")
    public ReglageDossierDto regler(@Valid @RequestBody ReglageDossierDto dto) {
        return dossiers.regler(dto);
    }

    // --- Pièces ---

    @GetMapping("/dossiers/{id}/pieces")
    public List<PieceDossierDto> pieces(@PathVariable UUID id) {
        return pieces.lister(id);
    }

    @PostMapping(value = "/dossiers/{id}/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public List<PieceDossierDto> deposer(@PathVariable UUID id, @RequestParam String libelle, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jusquAu,
                                         @RequestParam("fichier") MultipartFile fichier) {
        return pieces.deposer(id, libelle, jusquAu, fichier);
    }

    @GetMapping("/dossiers/{id}/pieces/{pieceId}")
    public ResponseEntity<byte[]> piece(@PathVariable UUID id, @PathVariable UUID pieceId) {
        return telecharger(pieces.fichier(id, pieceId));
    }

    @GetMapping("/pieces-etudiant")
    public List<PieceARenouvelerDto> aRenouveler() {
        return pieces.aRenouveler();
    }

    @PutMapping("/pieces-etudiant/{id}")
    public List<PieceDossierDto> changerValidite(@PathVariable UUID id, @RequestBody ValiditeDto dto) {
        return pieces.changerValidite(id, dto.jusquAu());
    }

    @DeleteMapping("/pieces-etudiant/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(@PathVariable UUID id) {
        pieces.retirer(id);
    }

    // --- Sanctions ---

    @GetMapping("/sanctions")
    public List<SanctionDto> sanctions(@RequestParam(required = false) UUID eleveId) {
        return sanctions.lister(eleveId);
    }

    @PostMapping("/sanctions")
    @ResponseStatus(HttpStatus.CREATED)
    public SanctionDto saisir(@Valid @RequestBody SanctionSaisieDto dto) {
        return sanctions.saisir(dto);
    }

    @PostMapping(value = "/sanctions/{id}/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SanctionDto joindre(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return sanctions.joindre(id, fichier);
    }

    @GetMapping("/sanctions/{id}/document")
    public ResponseEntity<byte[]> document(@PathVariable UUID id) {
        return telecharger(sanctions.fichier(id));
    }

    @PostMapping("/sanctions/{id}/annuler")
    public SanctionDto annuler(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return sanctions.annuler(id, dto.motif());
    }

    // --- Doublons ---

    @GetMapping("/doublons")
    public DoublonsDto doublons() {
        return doublons.lister();
    }

    @PostMapping("/doublons")
    @ResponseStatus(HttpStatus.CREATED)
    public FusionDto signaler(@Valid @RequestBody FusionSaisieDto dto) {
        return doublons.proposer(dto);
    }

    @PostMapping("/doublons/{id}/valider")
    public FusionDto valider(@PathVariable UUID id) {
        return doublons.valider(id);
    }

    @PostMapping("/doublons/{id}/refuser")
    public FusionDto refuser(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return doublons.refuser(id, dto.motif());
    }

    @PostMapping("/doublons/{id}/separer")
    public FusionDto separer(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return doublons.separer(id, dto.motif());
    }

    // --- Archivage ---

    @GetMapping("/archives")
    public ArchivesDto archives() {
        return archives.lister();
    }

    @PostMapping("/archives")
    public ArchivesDto archiver(@Valid @RequestBody ArchivageDto dto) {
        return archives.archiver(dto.eleveIds());
    }

    @DeleteMapping("/archives/{eleveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rouvrir(@PathVariable UUID eleveId) {
        archives.rouvrir(eleveId);
    }

    private static ResponseEntity<byte[]> telecharger(PieceEtudiantService.Fichier f) {
        return Telechargement.reponse(f.nom(), MediaTypeFactory.getMediaType(f.chemin()).orElse(MediaType.APPLICATION_OCTET_STREAM), f.contenu());
    }
}
