package com.gestionscolaire.controller;

import com.gestionscolaire.dto.DemandeTransfertEleveDto;
import com.gestionscolaire.model.DemandeTransfertEleve;
import com.gestionscolaire.service.DemandeTransfertEleveService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Transfert d'un élève vers un autre établissement de la plateforme : l'ADMINISTRATEUR de
 * l'origine propose, l'ADMINISTRATEUR de la destination accepte (crée un nouveau dossier élève
 * indépendant chez lui) ou refuse (rien ne change). L'historique de l'élève reste intégralement
 * dans l'établissement d'origine - cf. plan "Transfert inter-établissement".
 */
@RestController
@RequestMapping("/api/demandes-transfert")
@RequiredArgsConstructor
public class DemandeTransfertEleveController {

    private final DemandeTransfertEleveService demandeTransfertEleveService;

    @PostMapping("/proposer")
    public ResponseEntity<DemandeTransfertEleveDto> proposer(@RequestParam UUID eleveId,
                                                               @RequestParam UUID etablissementDestinationId,
                                                               @RequestParam(required = false) String motif,
                                                               @RequestParam UUID utilisateurProposantId) {
        DemandeTransfertEleve demande = demandeTransfertEleveService.proposer(eleveId, etablissementDestinationId, motif, utilisateurProposantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(demande));
    }

    @PostMapping("/{id}/accepter")
    public DemandeTransfertEleveDto accepter(@PathVariable UUID id, @RequestParam UUID utilisateurTraitantId) {
        return toDto(demandeTransfertEleveService.accepter(id, utilisateurTraitantId));
    }

    @PostMapping("/{id}/refuser")
    public DemandeTransfertEleveDto refuser(@PathVariable UUID id, @RequestParam UUID utilisateurTraitantId,
                                             @RequestParam(required = false) String commentaire) {
        return toDto(demandeTransfertEleveService.refuser(id, utilisateurTraitantId, commentaire));
    }

    /** Retire une demande encore en attente - seul l'établissement à l'origine peut l'annuler. */
    @PostMapping("/{id}/annuler")
    public DemandeTransfertEleveDto annuler(@PathVariable UUID id, @RequestParam UUID utilisateurAnnulantId) {
        return toDto(demandeTransfertEleveService.annuler(id, utilisateurAnnulantId));
    }

    @GetMapping("/{id}")
    public DemandeTransfertEleveDto findById(@PathVariable UUID id) {
        return toDto(demandeTransfertEleveService.findById(id));
    }

    /** Demandes en attente reçues par l'établissement courant (destinataire). */
    @GetMapping("/entrantes")
    public List<DemandeTransfertEleveDto> entrantes() {
        return demandeTransfertEleveService.findEntrantes().stream().map(this::toDto).toList();
    }

    /** Toutes les demandes envoyées par l'établissement courant (origine). */
    @GetMapping("/sortantes")
    public List<DemandeTransfertEleveDto> sortantes() {
        return demandeTransfertEleveService.findSortantes().stream().map(this::toDto).toList();
    }

    private DemandeTransfertEleveDto toDto(DemandeTransfertEleve d) {
        return new DemandeTransfertEleveDto(d.getId(), d.getEleveOrigineId(), d.getEtablissementOrigineId(),
                d.getEtablissementDestinationId(), d.getNom(), d.getPrenom(), d.getDateNaissance(),
                d.getLieuNaissance(), d.getSexe(), d.getMotif(), d.getStatut(),
                d.getProposePar() != null ? d.getProposePar().getId() : null, d.getDateProposition(),
                d.getTraiteePar() != null ? d.getTraiteePar().getId() : null, d.getDateTraitement(),
                d.getCommentaireReponse());
    }
}
