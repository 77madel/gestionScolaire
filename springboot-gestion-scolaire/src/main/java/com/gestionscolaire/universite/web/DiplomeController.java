package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.TypeDocument;
import com.gestionscolaire.universite.service.DiplomeService;
import com.gestionscolaire.universite.service.FondsDocument;
import com.gestionscolaire.universite.service.ModelesDiplome;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.SignaturesDocument;
import com.gestionscolaire.universite.web.DiplomeDtos.*;
import com.gestionscolaire.universite.web.JuryDtos.MotifDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

import java.util.List;
import java.util.UUID;

/** Attestations de réussite, diplômes, suppléments et registre. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class DiplomeController {

    private final DiplomeService diplomes;
    private final ModelesDiplome modeles;
    private final FondsDocument fonds;
    private final SignaturesDocument signatures;

    // --- Règles et modèles ---

    @GetMapping("/diplomes/parametres")
    public ParametresDto parametres() {
        return modeles.parametres();
    }

    @PutMapping("/diplomes/reglage")
    public ParametresDto regler(@Valid @RequestBody ReglageDiplomeDto dto) {
        return modeles.regler(dto);
    }

    @PutMapping("/diplomes/modeles")
    public ParametresDto valider(@Valid @RequestBody ModeleDto dto) {
        return modeles.valider(dto);
    }

    @PostMapping("/diplomes/modeles/apercu")
    public ResponseEntity<byte[]> apercu(@Valid @RequestBody ModeleDto dto) {
        return pdf(diplomes.apercu(dto));
    }

    @PostMapping("/diplomes/modeles/fonds")
    public FondDto deposerFond(@RequestParam MultipartFile fichier) {
        return fonds.deposer(fichier);
    }

    @GetMapping(value = "/diplomes/modeles/fonds/{id}/image", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] imageFond(@PathVariable UUID id) {
        return fonds.fond(id).getImage();
    }

    @PostMapping("/diplomes/modeles/signatures")
    public SignatureDto deposerSignature(@RequestParam MultipartFile fichier, @RequestParam String titulaire) {
        return signatures.deposer(fichier, titulaire);
    }

    @GetMapping(value = "/diplomes/modeles/signatures/{id}/image", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] imageSignature(@PathVariable UUID id) {
        return signatures.image(id);
    }

    @PutMapping("/diplomes/formations/{id}/competences")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void competences(@PathVariable UUID id, @Valid @RequestBody CompetencesDto dto) {
        diplomes.decrireCompetences(id, dto.competences());
    }

    // --- Dossiers ---

    @GetMapping("/diplomes/candidats")
    public CandidatsDto candidats(@RequestParam UUID annee, @RequestParam UUID formation) {
        return diplomes.candidats(annee, formation);
    }

    @PutMapping("/diplomes/quitus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitus(@Valid @RequestBody QuitusSaisieDto dto) {
        diplomes.noterQuitus(dto);
    }

    @PostMapping("/diplomes/semestres-reconnus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reconnaitre(@Valid @RequestBody ReconnaissanceDto dto) {
        diplomes.reconnaitre(dto);
    }

    @DeleteMapping("/diplomes/semestres-reconnus/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerReconnaissance(@PathVariable UUID id) {
        diplomes.retirerReconnaissance(id);
    }

    // --- Documents et registre ---

    @PostMapping("/diplomes/documents")
    public ResponseEntity<byte[]> editer(@Valid @RequestBody EditionDto dto) {
        return pdf(diplomes.editer(dto));
    }

    @PostMapping("/diplomes/documents/imprimer")
    public ResponseEntity<byte[]> imprimer(@Valid @RequestBody ImpressionDto dto) {
        return pdf(diplomes.imprimer(dto.documentIds()));
    }

    @GetMapping("/diplomes/registre")
    public RegistreDto registre(@RequestParam TypeDocument type, @RequestParam int annee) {
        return diplomes.registre(type, annee);
    }

    @GetMapping("/diplomes/registre/excel")
    public ResponseEntity<byte[]> classeur(@RequestParam TypeDocument type, @RequestParam int annee) {
        PlanningService.Document d = diplomes.classeur(type, annee);
        return Telechargement.reponse(d.nom(), Telechargement.EXCEL, d.contenu());
    }

    @PostMapping("/diplomes/documents/{id}/remettre")
    public DocumentDto remettre(@PathVariable UUID id, @Valid @RequestBody RemiseDto dto) {
        return diplomes.remettre(id, dto);
    }

    @PostMapping("/diplomes/documents/{id}/dupliquer")
    public DocumentDto dupliquer(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return diplomes.dupliquer(id, dto.motif());
    }

    @PostMapping("/diplomes/documents/{id}/annuler")
    public DocumentDto annuler(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return diplomes.annuler(id, dto.motif());
    }

    @GetMapping("/mes-documents")
    public List<MonDocumentDto> miens() {
        return diplomes.miens();
    }

    private static ResponseEntity<byte[]> pdf(PlanningService.Document document) {
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }
}
