package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.NoteDto;
import com.gestionscolaire.model.Note;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EvaluationRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.NoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * La saisie est refusée (409) si la date limite de la période est dépassée
 * - cf. NOT-05 - sauf déverrouillage exceptionnel géré côté administration.
 */
@RestController
@RequestMapping("/api/notes")
@RequiredArgsConstructor
public class NoteController {

    private final NoteService noteService;
    private final EvaluationRepository evaluationRepository;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;

    @GetMapping("/{id}")
    public NoteDto findById(@PathVariable UUID id) {
        return toDto(noteService.findById(id));
    }

    /** Corbeille : notes soft-supprimées de l'établissement courant - cf. plan "Soft-delete". */
    @GetMapping("/supprimes")
    public List<NoteDto> supprimes() {
        return noteService.findSupprimes().stream().map(this::toDto).toList();
    }

    /** Liste complète d'une évaluation (tous élèves) : jamais pour ÉLÈVE/PARENT - cf. COM-03. */
    @GetMapping("/evaluation/{evaluationId}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE')")
    public List<NoteDto> findByEvaluation(@PathVariable UUID evaluationId) {
        return noteService.findByEvaluation(evaluationId).stream().map(this::toDto).toList();
    }

    @GetMapping("/eleve/{eleveId}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId)) "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public Page<NoteDto> findByEleve(@PathVariable UUID eleveId, @PageableDefault(size = 20) Pageable pageable) {
        return noteService.findByEleve(eleveId, pageable).map(this::toDto);
    }

    @GetMapping("/moyenne-matiere")
    public BigDecimal moyenneMatiere(@RequestParam UUID eleveId, @RequestParam UUID matiereId, @RequestParam UUID periodeId) {
        return com.gestionscolaire.regles.Moyennes.affichee(noteService.moyenneMatiere(eleveId, matiereId, periodeId));
    }

    @PostMapping
    public ResponseEntity<NoteDto> saisir(@Valid @RequestBody NoteDto dto) {
        Note creee = noteService.saisir(toEntity(dto));
        journalAuditService.tracer(utilisateurConnecte(), "SAISIE_NOTE", "Note", creee.getId(),
                null, creee.getValeur().toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(creee));
    }

    @PutMapping("/{id}")
    public NoteDto update(@PathVariable UUID id, @Valid @RequestBody NoteDto dto) {
        // Valeur d'avant lue explicitement pour l'audit : noteService.update() ne renvoie que l'état après coup.
        BigDecimal ancienneValeur = noteService.findById(id).getValeur();
        Note miseAJour = noteService.update(id, toEntity(dto));
        journalAuditService.tracer(utilisateurConnecte(), "MODIFICATION_NOTE", "Note", id,
                ancienneValeur != null ? ancienneValeur.toString() : null, miseAJour.getValeur().toString());
        return toDto(miseAJour);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        BigDecimal ancienneValeur = noteService.findById(id).getValeur();
        noteService.deleteById(id);
        journalAuditService.tracer(utilisateurConnecte(), "SUPPRESSION_NOTE", "Note", id,
                ancienneValeur != null ? ancienneValeur.toString() : null, null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restaurer")
    public NoteDto restaurer(@PathVariable UUID id) {
        Note restauree = noteService.restaurer(id);
        journalAuditService.tracer(utilisateurConnecte(), "RESTAURATION_NOTE", "Note", id,
                null, restauree.getValeur() != null ? restauree.getValeur().toString() : null);
        return toDto(restauree);
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    private Note toEntity(NoteDto dto) {
        Note n = new Note();
        n.setId(dto.id());
        evaluationRepository.findById(dto.evaluationId()).ifPresent(n::setEvaluation);
        eleveRepository.findById(dto.eleveId()).ifPresent(n::setEleve);
        n.setValeur(dto.valeur());
        if (dto.saisiParId() != null) {
            utilisateurRepository.findById(dto.saisiParId()).ifPresent(n::setSaisiPar);
        }
        n.setDateSaisie(dto.dateSaisie() != null ? dto.dateSaisie() : LocalDateTime.now());
        return n;
    }

    private NoteDto toDto(Note n) {
        return new NoteDto(n.getId(), n.getEvaluation().getId(), n.getEleve().getId(), n.getValeur(),
                n.getSaisiPar() != null ? n.getSaisiPar().getId() : null, n.getDateSaisie());
    }
}
