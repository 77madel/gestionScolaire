package com.gestionscolaire.controller;

import com.gestionscolaire.dto.PaiementScolariteDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.pdf.RecuPaiementPdfGenerator;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.PaiementScolariteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
    private final EtablissementRepository etablissementRepository;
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

    /**
     * Situation de paiement consolidée (montant dû, payé, reste à payer, retard éventuel) - relie
     * les différents types de paiement entre eux, cf. signalement "les paiements fonctionnent
     * indépendamment les uns des autres, pas de véritable suivi".
     */
    @GetMapping("/situation")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public com.gestionscolaire.dto.SituationPaiementDto situation(@RequestParam UUID eleveId, @RequestParam UUID anneeScolaireId) {
        return paiementScolariteService.situation(eleveId, anneeScolaireId);
    }

    /** Même situation consolidée, pour tous les élèves inscrits d'une classe à la fois - vue d'ensemble. */
    @GetMapping("/situation/classe/{classeId}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE')")
    public List<com.gestionscolaire.dto.SituationPaiementEleveDto> situationParClasse(
            @PathVariable UUID classeId, @RequestParam UUID anneeScolaireId) {
        return paiementScolariteService.situationParClasse(classeId, anneeScolaireId);
    }

    /**
     * Élèves en retard de paiement ou pas encore soldés, toutes classes confondues - alerte
     * établissement entier, sans avoir à choisir une classe à la fois.
     */
    @GetMapping("/alertes")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE')")
    public List<com.gestionscolaire.dto.SituationPaiementEleveDto> alertes(@RequestParam UUID anneeScolaireId) {
        return paiementScolariteService.alertesPaiement(anneeScolaireId);
    }

    /**
     * Chiffre d'affaires, recouvrement et comparaison avec les années précédentes - cf.
     * signalement "pas de chiffre d'affaires global, de statistiques financières détaillées".
     */
    @GetMapping("/statistiques")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE')")
    public com.gestionscolaire.dto.StatistiqueFinanciereDto statistiques(@RequestParam UUID anneeScolaireId) {
        return paiementScolariteService.statistiquesFinancieres(anneeScolaireId);
    }

    /** Reçu PDF imprimable/téléchargeable d'un paiement - cf. signalement "pas de reçu imprimable". */
    @GetMapping("/{id}/recu/pdf")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildPaiement(#id, authentication)")
    public ResponseEntity<byte[]> telechargerRecu(@PathVariable UUID id) {
        PaiementScolarite paiement = paiementScolariteService.findById(id);
        Etablissement etablissement = etablissementRepository.findById(TenantContext.get()).orElse(null);
        com.gestionscolaire.dto.SituationPaiementDto situation = paiementScolariteService.situation(
                paiement.getEleve().getId(), paiement.getAnneeScolaire().getId());
        byte[] pdf = RecuPaiementPdfGenerator.generer(paiement, etablissement, situation);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition",
                        "inline; filename=\"recu-" + (paiement.getNumeroRecu() != null ? paiement.getNumeroRecu() : paiement.getId()) + ".pdf\"")
                .body(pdf);
    }

    @PostMapping
    public ResponseEntity<PaiementScolariteDto> enregistrer(@Valid @RequestBody PaiementScolariteDto dto) {
        PaiementScolarite p = new PaiementScolarite();
        p.setEleve(eleveRepository.findById(dto.eleveId())
                .orElseThrow(() -> new ResourceNotFoundException("Élève", dto.eleveId())));
        p.setAnneeScolaire(anneeScolaireRepository.findById(dto.anneeScolaireId())
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId())));
        p.setType(dto.type());
        p.setMontant(dto.montant());
        p.setDatePaiement(dto.datePaiement());
        p.setStatut(dto.statut());
        p.setEncaissePar(utilisateurConnecte());
        // numeroRecu n'est jamais accepté du client : il est toujours attribué par le serveur
        // (cf. PaiementScolariteServiceImpl.enregistrerPaiement/genererNumeroRecu).
        PaiementScolarite enregistre = paiementScolariteService.enregistrerPaiement(p);
        journalAuditService.tracer(utilisateurConnecte(), "ENREGISTREMENT_PAIEMENT", "PaiementScolarite",
                enregistre.getId(), null, enregistre.getMontant() + " (" + enregistre.getNumeroRecu() + ")");
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(enregistre));
    }

    /** Motif d'une annulation, repris sur le reçu. */
    public record MotifDto(@jakarta.validation.constraints.NotBlank(message = "Indiquez le motif de l'annulation.")
                           @jakarta.validation.constraints.Size(max = 300) String motif) {
    }

    @PostMapping("/{id}/annulation")
    public PaiementScolariteDto demanderAnnulation(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return tracer("DEMANDE_ANNULATION_PAIEMENT", paiementScolariteService.demanderAnnulation(id, dto.motif(), utilisateurConnecte()), dto.motif());
    }

    @PostMapping("/{id}/annulation/accepter")
    public PaiementScolariteDto accepterAnnulation(@PathVariable UUID id) {
        PaiementScolarite annule = paiementScolariteService.accepterAnnulation(id, utilisateurConnecte());
        return tracer("ANNULATION_PAIEMENT", annule, annule.getAnnulationMotif());
    }

    @PostMapping("/{id}/annulation/refuser")
    public PaiementScolariteDto refuserAnnulation(@PathVariable UUID id) {
        return tracer("REFUS_ANNULATION_PAIEMENT", paiementScolariteService.refuserAnnulation(id), null);
    }

    private PaiementScolariteDto tracer(String action, PaiementScolarite p, String motif) {
        journalAuditService.tracer(utilisateurConnecte(), action, "PaiementScolarite", p.getId(),
                p.getMontant() + " (" + p.getNumeroRecu() + ")", motif);
        return toDto(p);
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
                p.getType(), p.getMontant(), p.getDatePaiement(), p.getStatut(), p.getNumeroRecu(),
                p.getEncaissePar() == null ? null : p.getEncaissePar().getPrenom() + " " + p.getEncaissePar().getNom(),
                p.getAnnulationMotif(), p.getAnnulationDemandeeLe(), p.getAnnuleLe());
    }
}
