package com.gestionscolaire.controller;

import com.gestionscolaire.dto.PaiementScolariteDto;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.PaiementScolariteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/paiements-scolarite")
@RequiredArgsConstructor
public class PaiementScolariteController {

    private final PaiementScolariteService paiementScolariteService;
    private final EleveRepository eleveRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;

    /** Corbeille : paiements soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    @GetMapping("/supprimes")
    public List<PaiementScolariteDto> supprimes() {
        return paiementScolariteService.findSupprimes().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildPaiement(#id, authentication)")
    public PaiementScolariteDto findById(@PathVariable UUID id) {
        return toDto(paiementScolariteService.findById(id));
    }

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public List<PaiementScolariteDto> findByEleveEtAnnee(@RequestParam UUID eleveId, @RequestParam UUID anneeScolaireId) {
        return paiementScolariteService.findByEleveEtAnnee(eleveId, anneeScolaireId).stream().map(this::toDto).toList();
    }

    @PostMapping
    public ResponseEntity<PaiementScolariteDto> enregistrer(@Valid @RequestBody PaiementScolariteDto dto) {
        PaiementScolarite p = new PaiementScolarite();
        eleveRepository.findById(dto.eleveId()).ifPresent(p::setEleve);
        anneeScolaireRepository.findById(dto.anneeScolaireId()).ifPresent(p::setAnneeScolaire);
        p.setType(dto.type());
        p.setMontant(dto.montant());
        p.setDatePaiement(dto.datePaiement());
        p.setStatut(dto.statut());
        // numeroRecu n'est jamais accepté du client : il est toujours attribué par le serveur
        // (cf. PaiementScolariteServiceImpl.enregistrerPaiement/genererNumeroRecu).
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(p);
        journalAuditService.tracer(utilisateurConnecte(), "ENREGISTREMENT_PAIEMENT", "PaiementScolarite",
                enregistre.getId(), null, enregistre.getMontant() + " (" + enregistre.getNumeroRecu() + ")");
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(enregistre));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        PaiementScolarite existant = paiementScolariteService.findById(id);
        paiementScolariteService.deleteById(id);
        journalAuditService.tracer(utilisateurConnecte(), "SUPPRESSION_PAIEMENT", "PaiementScolarite", id,
                existant.getMontant() + " (" + existant.getNumeroRecu() + ")", null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restaurer")
    public PaiementScolariteDto restaurer(@PathVariable UUID id) {
        return toDto(paiementScolariteService.restaurer(id));
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    private PaiementScolariteDto toDto(PaiementScolarite p) {
        return new PaiementScolariteDto(p.getId(), p.getEleve().getId(), p.getAnneeScolaire().getId(),
                p.getType(), p.getMontant(), p.getDatePaiement(), p.getStatut(), p.getNumeroRecu());
    }
}
