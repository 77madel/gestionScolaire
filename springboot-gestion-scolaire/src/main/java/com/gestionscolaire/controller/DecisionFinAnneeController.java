package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.DecisionFinAnneeDto;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.DecisionFinAnneeService;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Expose la règle centrale du cahier des charges : proposer() suggère une décision
 * (sans effet sur la scolarité de l'élève), valider() est la SEULE action qui déclenche
 * réellement le passage/redoublement/sortie - et exige explicitement un utilisateur
 * administrateur validateur.
 */
@RestController
@RequestMapping("/api/decisions-fin-annee")
@RequiredArgsConstructor
public class DecisionFinAnneeController {

    private final DecisionFinAnneeService decisionFinAnneeService;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;

    @GetMapping("/{id}")
    public DecisionFinAnneeDto findById(@PathVariable UUID id) {
        return toDto(decisionFinAnneeService.findById(id));
    }

    @GetMapping("/en-attente")
    public Page<DecisionFinAnneeDto> findEnAttente(@RequestParam UUID anneeScolaireId,
                                                     @PageableDefault(size = 20) Pageable pageable) {
        return decisionFinAnneeService.findEnAttente(anneeScolaireId, pageable).map(this::toDto);
    }

    /** Campagne de réinscription INS-04 : élèves validés sans inscription pour l'année donnée. */
    @GetMapping("/a-reinscrire")
    public List<DecisionFinAnneeDto> findAReinscrire(@RequestParam UUID anneeScolaireActiveId) {
        return decisionFinAnneeService.findAReinscrire(anneeScolaireActiveId).stream().map(this::toDto).toList();
    }

    @PostMapping("/proposer")
    public ResponseEntity<DecisionFinAnneeDto> proposer(@RequestParam UUID eleveId, @RequestParam UUID anneeScolaireId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new IllegalArgumentException("Élève introuvable : " + eleveId));
        DecisionFinAnnee decision = decisionFinAnneeService.proposer(eleve, anneeScolaireId);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(decision));
    }

    /** Campagne de fin d'année (INS-09) : propose automatiquement une décision pour toute la classe. */
    @PostMapping("/proposer-masse")
    public List<DecisionFinAnneeDto> proposerPourClasse(@RequestParam UUID classeId, @RequestParam UUID anneeScolaireId) {
        return decisionFinAnneeService.proposerPourClasse(classeId, anneeScolaireId).stream().map(this::toDto).toList();
    }

    /**
     * Validation explicite par l'administration - seule action qui fait basculer
     * l'élève au niveau supérieur, en redoublement, ou en sortie.
     */
    @PostMapping("/{id}/valider")
    public DecisionFinAnneeDto valider(@PathVariable UUID id,
                                        @RequestParam UUID utilisateurValidateurId,
                                        @RequestParam(required = false) UUID niveauValideId,
                                        @RequestParam(required = false) com.gestionscolaire.model.enums.TypeDecision typeDecision) {
        DecisionFinAnnee avant = decisionFinAnneeService.findById(id);
        String ancienneValeur = avant.getStatut() + " / " + avant.getTypeDecision();

        DecisionFinAnnee validee = decisionFinAnneeService.valider(id, utilisateurValidateurId, niveauValideId, typeDecision);

        Utilisateur validateur = utilisateurRepository.findById(utilisateurValidateurId).orElse(null);
        String nouvelleValeur = validee.getStatut() + " / " + validee.getTypeDecision()
                + (validee.getNiveauValide() != null ? " -> " + validee.getNiveauValide().getLibelle() : "");
        journalAuditService.tracer(validateur, "VALIDATION_DECISION_FIN_ANNEE", "DecisionFinAnnee", id,
                ancienneValeur, nouvelleValeur);

        return toDto(validee);
    }

    private DecisionFinAnneeDto toDto(DecisionFinAnnee d) {
        return new DecisionFinAnneeDto(d.getId(), d.getEleve().getId(), d.getAnneeScolaire().getId(),
                d.getTypeDecision(), d.getNiveauPropose() != null ? d.getNiveauPropose().getId() : null,
                d.getNiveauValide() != null ? d.getNiveauValide().getId() : null,
                d.getDateProposition(), d.getDateValidation(),
                d.getValidePar() != null ? d.getValidePar().getId() : null, d.getStatut(),
                d.getMotifSortie(), d.getMoyenneAnnuelle(), d.isAExaminer(), d.isAlerteRedoublements());
    }
}
