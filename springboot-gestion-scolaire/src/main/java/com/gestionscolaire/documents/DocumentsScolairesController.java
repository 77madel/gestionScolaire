package com.gestionscolaire.documents;

import com.gestionscolaire.dto.DocumentsDtos.*;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.TypeDocumentScolaire;
import com.gestionscolaire.web.Telechargement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Certificats, attestations, relevés et listes : délivrance, registre, modèles, vérification publique et copie pour les familles. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DocumentsScolairesController {

    private final DocumentsScolairesService documents;
    private final DossierEleveService dossiers;
    private final ReglagesDocumentsService reglages;

    @GetMapping("/documents-scolaires")
    public Page<DocumentDto> registre(@RequestParam(required = false) String recherche, @RequestParam(required = false) TypeDocumentScolaire type, @PageableDefault(size = 20) Pageable page) {
        return documents.registre(recherche, type, page);
    }

    @PostMapping("/documents-scolaires")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDto delivrer(@Valid @RequestBody DemandeDocumentDto dto) {
        return documents.delivrer(dto);
    }

    @GetMapping("/documents-scolaires/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return pdf(documents.pdf(id, false));
    }

    @PostMapping("/documents-scolaires/{id}/annuler")
    public DocumentDto annuler(@PathVariable UUID id, @Valid @RequestBody AnnulationDocumentDto dto) {
        return documents.annuler(id, dto);
    }

    @GetMapping("/documents-scolaires/eleve/{eleveId}")
    public List<DocumentDto> deLEleve(@PathVariable UUID eleveId) {
        return documents.deLEleve(eleveId);
    }

    @GetMapping("/documents-scolaires/eleve/{eleveId}/dossier")
    public ResponseEntity<byte[]> dossier(@PathVariable UUID eleveId) {
        DocumentsScolairesService.Fichier f = dossiers.dossier(eleveId);
        return Telechargement.reponse(f.nom(), MediaType.parseMediaType("application/zip"), f.contenu());
    }

    @GetMapping("/documents-scolaires/anciens")
    public Page<AncienEleveDto> anciens(@RequestParam(required = false) String recherche, @RequestParam(required = false) MotifSortie motif, @PageableDefault(size = 20) Pageable page) {
        return dossiers.anciens(recherche, motif, page);
    }

    @GetMapping("/documents-scolaires/reglages")
    public ReglagesDocumentsDto reglages() {
        return reglages.lire();
    }

    @PutMapping("/documents-scolaires/reglages")
    public ReglagesDocumentsDto regler(@Valid @RequestBody ReglageDocumentDto dto) {
        return reglages.enregistrer(dto);
    }

    @PutMapping("/documents-scolaires/reglages/modeles/{type}")
    public ReglagesDocumentsDto ecrire(@PathVariable TypeDocumentScolaire type, @Valid @RequestBody ModeleSaisieDto dto) {
        return reglages.ecrire(type, dto);
    }

    @DeleteMapping("/documents-scolaires/reglages/modeles/{type}")
    public ReglagesDocumentsDto revenir(@PathVariable TypeDocumentScolaire type) {
        return reglages.revenir(type);
    }

    @PostMapping("/documents-scolaires/reglages/modeles/{type}/apercu")
    public ResponseEntity<byte[]> apercu(@PathVariable TypeDocumentScolaire type, @Valid @RequestBody ModeleSaisieDto dto) {
        return pdf(documents.apercu(type, dto));
    }

    @GetMapping("/documents-scolaires/reglages/images/{quoi}")
    public ResponseEntity<byte[]> image(@PathVariable String quoi) {
        byte[] image = reglages.image(quoi);
        return ResponseEntity.ok().contentType(image[0] == (byte) 0x89 ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG).body(image);
    }

    @PostMapping(value = "/documents-scolaires/reglages/images/{quoi}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReglagesDocumentsDto deposer(@PathVariable String quoi, @RequestParam("fichier") MultipartFile fichier) {
        return reglages.deposer(quoi, fichier);
    }

    @DeleteMapping("/documents-scolaires/reglages/images/{quoi}")
    public ReglagesDocumentsDto retirer(@PathVariable String quoi) {
        return reglages.retirer(quoi);
    }

    /** Page du QR code, sans compte. */
    @GetMapping("/public/documents-scolaires/{code}")
    public DocumentPublicDto verifier(@PathVariable String code) {
        return documents.verifier(code);
    }

    // --- Familles ---

    @GetMapping("/espace-eleve/documents/{eleveId}")
    @PreAuthorize("hasAnyRole('ELEVE','PARENT') and @securityService.isSelfOrChild(#eleveId, authentication)")
    public List<DocumentDto> pourLaFamille(@PathVariable UUID eleveId) {
        return documents.pourLaFamille(eleveId);
    }

    @GetMapping("/espace-eleve/documents/{eleveId}/{id}/pdf")
    @PreAuthorize("hasAnyRole('ELEVE','PARENT') and @securityService.isSelfOrChild(#eleveId, authentication)")
    public ResponseEntity<byte[]> copie(@PathVariable UUID eleveId, @PathVariable UUID id) {
        return pdf(documents.copie(eleveId, id));
    }

    private static ResponseEntity<byte[]> pdf(DocumentsScolairesService.Fichier f) {
        return Telechargement.reponse(f.nom(), MediaType.APPLICATION_PDF, f.contenu());
    }
}
