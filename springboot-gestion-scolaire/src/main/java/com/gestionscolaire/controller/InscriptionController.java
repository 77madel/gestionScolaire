package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.CarteEleveDto;
import com.gestionscolaire.dto.InscriptionDto;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.service.CarteEleveService;
import com.gestionscolaire.service.InscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inscriptions")
@RequiredArgsConstructor
public class InscriptionController {

    private final InscriptionService inscriptionService;
    private final CarteEleveService carteEleveService;
    private final com.gestionscolaire.service.DossierInscriptionService dossierService;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;

    @GetMapping("/{id}")
    public InscriptionDto findById(@PathVariable UUID id) {
        return toDto(inscriptionService.findById(id));
    }

    /** actifsUniquement=true exclut les élèves marqués sortis - utilisé par l'appel et les cartes élèves. */
    @GetMapping("/classe/{classeId}")
    public Page<InscriptionDto> findByClasse(@PathVariable UUID classeId,
                                              @RequestParam(required = false, defaultValue = "false") boolean actifsUniquement,
                                              @PageableDefault(size = 20) Pageable pageable) {
        Page<Inscription> page = actifsUniquement
                ? inscriptionService.findActifsByClasse(classeId, pageable)
                : inscriptionService.findByClasse(classeId, pageable);
        return page.map(this::toDto);
    }

    @GetMapping("/eleve/{eleveId}/historique")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public Page<InscriptionDto> historiqueEleve(@PathVariable UUID eleveId, @PageableDefault(size = 20) Pageable pageable) {
        return inscriptionService.historiqueEleve(eleveId, pageable).map(this::toDto);
    }

    @PostMapping
    public ResponseEntity<InscriptionDto> inscrire(@Valid @RequestBody InscriptionDto dto) {
        Eleve eleve = eleveRepository.findById(dto.eleveId())
                .orElseThrow(() -> new IllegalArgumentException("Élève introuvable : " + dto.eleveId()));
        Classe classe = classeRepository.findById(dto.classeId())
                .orElseThrow(() -> new IllegalArgumentException("Classe introuvable : " + dto.classeId()));
        Inscription creee = inscriptionService.inscrire(eleve, classe, dto.type(), new InscriptionService.Provenance(dto.origine(), dto.etablissementOrigine(),
                dto.canalSaisie() == com.gestionscolaire.model.enums.CanalSaisie.IMPORT ? dto.canalSaisie() : com.gestionscolaire.model.enums.CanalSaisie.SECRETARIAT));
        dossierService.annoncerAttente();
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(creee));
    }

    /**
     * Valide le dossier d'inscription puis déclenche automatiquement la génération
     * de la carte d'élève - cf. règle de gestion "la carte n'est générée que si le
     * dossier est validé".
     */
    @PostMapping("/{id}/valider")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMINISTRATEUR')")
    public ResponseEntity<CarteEleveDto> valider(@PathVariable UUID id) {
        var carte = dossierService.valider(id);
        CarteEleveDto dto = new CarteEleveDto(carte.getId(), carte.getEleve().getId(),
                carte.getAnneeScolaire().getId(), carte.getNumeroVersion(), carteEleveService.lien(carte),
                carte.getDateEdition(), carte.getDateValidite(), carte.getFichierPdf(), carte.getStatut());
        return ResponseEntity.ok(dto);
    }

    /** Transfert de classe en cours d'année, avec historique via le journal d'audit - cf. CLS-03. */
    @PostMapping("/{id}/transferer")
    public InscriptionDto transferer(@PathVariable UUID id, @RequestParam UUID classeId,
                                      @RequestParam UUID utilisateurId, @RequestParam(required = false) String motif) {
        return toDto(inscriptionService.transfererClasse(id, classeId, utilisateurId, motif));
    }

    /** Marque le dossier comme incomplet (pièces manquantes...) avec motif - cf. INS-06. */
    @PostMapping("/{id}/incomplet")
    public InscriptionDto marquerIncomplet(@PathVariable UUID id, @RequestParam String motif) {
        return toDto(inscriptionService.marquerIncomplet(id, motif));
    }

    /** Rejette le dossier avec motif - cf. INS-06. */
    @PostMapping("/{id}/rejeter")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMINISTRATEUR')")
    public InscriptionDto rejeter(@PathVariable UUID id, @RequestParam String motif) {
        return toDto(dossierService.refuser(id, motif));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        inscriptionService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private InscriptionDto toDto(Inscription i) {
        return new InscriptionDto(i.getId(), i.getEleve().getId(), i.getClasse().getId(),
                i.getAnneeScolaire().getId(), i.getType(), i.getDateInscription(), i.getStatut(),
                i.getPiecesJustificatives(), i.getFraisPayes(), i.getMotifStatut(),
                i.getOrigine(), i.getEtablissementOrigine(), i.getCanalSaisie(), i.getProvisoireJusquAu());
    }
}
