package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.AccesPublic;
import com.gestionscolaire.universite.service.AdmissionService;
import com.gestionscolaire.universite.service.CandidatureEnLigneService;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AccesDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AdressePubliqueDto;
import com.gestionscolaire.universite.web.ScolariteDto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Campagnes d'admission et candidatures. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class AdmissionController {

    private final AdmissionService admissionService;
    private final CandidatureEnLigneService candidatureEnLigneService;
    private final AccesPublic accesPublic;

    @GetMapping("/campagnes")
    public List<CampagneDto> campagnes(@RequestParam UUID annee) {
        return admissionService.campagnes(annee);
    }

    @PostMapping("/campagnes")
    @ResponseStatus(HttpStatus.CREATED)
    public CampagneDto creerCampagne(@Valid @RequestBody CampagneSaisieDto dto) {
        return admissionService.creerCampagne(dto);
    }

    @PutMapping("/campagnes/{id}")
    public CampagneDto modifierCampagne(@PathVariable UUID id, @Valid @RequestBody CampagneSaisieDto dto) {
        return admissionService.modifierCampagne(id, dto);
    }

    @DeleteMapping("/campagnes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerCampagne(@PathVariable UUID id) {
        admissionService.supprimerCampagne(id);
    }

    @GetMapping("/campagnes/{id}/candidatures")
    public List<CandidatureResumeDto> candidatures(@PathVariable UUID id) {
        return admissionService.candidatures(id);
    }

    @PostMapping("/campagnes/{id}/candidatures")
    @ResponseStatus(HttpStatus.CREATED)
    public CandidatureDto creer(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean confirme,
                                @Valid @RequestBody CandidatureSaisieDto dto) {
        return admissionService.creer(id, dto, confirme);
    }

    /** Recherche sans effet : POST parce que l'identité du candidat ne doit pas figurer dans une adresse. */
    @PostMapping("/campagnes/{id}/doublons")
    public List<DoublonDto> doublons(@PathVariable UUID id, @RequestParam(required = false) UUID exclue,
                                     @Valid @RequestBody CandidatureSaisieDto dto) {
        return admissionService.doublons(id, exclue, dto);
    }

    @GetMapping("/candidatures/{id}")
    public CandidatureDto candidature(@PathVariable UUID id) {
        return admissionService.detail(id);
    }

    @PutMapping("/candidatures/{id}")
    public CandidatureDto modifier(@PathVariable UUID id, @Valid @RequestBody CandidatureSaisieDto dto) {
        return admissionService.modifier(id, dto);
    }

    @DeleteMapping("/candidatures/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        admissionService.supprimer(id);
    }

    @PostMapping("/candidatures/{id}/soumettre")
    public CandidatureDto soumettre(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean confirme) {
        return admissionService.soumettre(id, confirme);
    }

    /** Partie de l'adresse publique propre à l'université, à donner aux candidats. */
    @GetMapping("/campagnes/adresse-publique")
    public AdressePubliqueDto adressePublique() {
        return new AdressePubliqueDto(accesPublic.identifiantPublic());
    }

    /** Le candidat a perdu son code : l'ancien cesse de fonctionner. */
    @PostMapping("/candidatures/{id}/nouveau-code")
    public AccesDto nouveauCode(@PathVariable UUID id) {
        return candidatureEnLigneService.nouveauCode(id);
    }

    @PostMapping("/candidatures/{id}/decision")
    public CandidatureDto decider(@PathVariable UUID id, @Valid @RequestBody DecisionDto dto) {
        return admissionService.decider(id, dto);
    }

    @PostMapping(value = "/candidatures/{id}/pieces/{pieceId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CandidatureDto deposerPiece(@PathVariable UUID id, @PathVariable UUID pieceId,
                                       @RequestParam("fichier") MultipartFile fichier) {
        return admissionService.deposerPiece(id, pieceId, fichier);
    }

    @PostMapping("/candidatures/{id}/pieces/{pieceId}/controle")
    public CandidatureDto controlerPiece(@PathVariable UUID id, @PathVariable UUID pieceId,
                                         @Valid @RequestBody ControlePieceDto dto) {
        return admissionService.controlerPiece(id, pieceId, dto);
    }

    @GetMapping("/candidatures/{id}/pieces/{pieceId}")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id, @PathVariable UUID pieceId) {
        AdmissionService.Fichier fichier = admissionService.fichier(id, pieceId);
        return Telechargement.reponse(fichier.nom(),
                MediaTypeFactory.getMediaType(fichier.chemin()).orElse(MediaType.APPLICATION_OCTET_STREAM), fichier.contenu());
    }
}
