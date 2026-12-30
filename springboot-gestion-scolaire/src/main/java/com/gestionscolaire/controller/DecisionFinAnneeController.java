package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.DecisionFinAnneeDto;
import com.gestionscolaire.dto.PassageDtos.ChoixConseilDto;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.DecisionFinAnneeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Expose la règle centrale du cahier des charges : proposer() suggère une décision
 * (sans effet sur la scolarité de l'élève), valider() est la SEULE action qui déclenche
 * réellement le passage/redoublement/sortie. Le conseil de classe
 * et les décisions en lot sont dans PassageController.
 */
@RestController
@RequestMapping("/api/decisions-fin-annee")
@RequiredArgsConstructor
public class DecisionFinAnneeController {

    private final DecisionFinAnneeService decisionFinAnneeService;
    private final EleveRepository eleveRepository;
    private final AuteurCourant auteur;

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

    /**
     * Validation explicite par l'administration - seule action qui fait basculer
     * l'élève au niveau supérieur, en redoublement, ou en sortie.
     */
    @PostMapping("/{id}/valider")
    public DecisionFinAnneeDto valider(@PathVariable UUID id, @Valid @RequestBody ChoixConseilDto choix) {
        DecisionFinAnnee avant = decisionFinAnneeService.findById(id);
        String ancienneValeur = avant.getStatut() + " / " + avant.getTypeDecision();
        DecisionFinAnnee validee = decisionFinAnneeService.valider(id, auteur.id(), choix);
        String nouvelleValeur = validee.getStatut() + " / " + validee.getTypeDecision()
                + (validee.getNiveauValide() != null ? " -> " + validee.getNiveauValide().getLibelle() : "") + (validee.getMotif() == null ? "" : " : " + validee.getMotif());
        auteur.tracer("VALIDATION_DECISION_FIN_ANNEE", "DecisionFinAnnee", id,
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
