package com.gestionscolaire.controller;

import com.gestionscolaire.dto.IncidentDisciplineDto;
import com.gestionscolaire.model.IncidentDiscipline;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.IncidentDisciplineService;
import com.gestionscolaire.service.JournalAuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/incidents-discipline")
@RequiredArgsConstructor
public class IncidentDisciplineController {

    private final IncidentDisciplineService incidentDisciplineService;
    private final EleveRepository eleveRepository;
    private final PeriodeRepository periodeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;

    @GetMapping("/{id}")
    public IncidentDisciplineDto findById(@PathVariable UUID id) {
        return toDto(incidentDisciplineService.findById(id));
    }

    @GetMapping("/eleve/{eleveId}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId)) "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public List<IncidentDisciplineDto> findByEleve(@PathVariable UUID eleveId) {
        return incidentDisciplineService.findByEleve(eleveId).stream().map(this::toDto).toList();
    }

    @PostMapping
    public ResponseEntity<IncidentDisciplineDto> enregistrer(@Valid @RequestBody IncidentDisciplineDto dto) {
        IncidentDiscipline enregistre = incidentDisciplineService.enregistrer(toEntity(dto));
        journalAuditService.tracer(utilisateurConnecte(), "CREATION_INCIDENT", "IncidentDiscipline",
                enregistre.getId(), null, enregistre.getMotif());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(enregistre));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        IncidentDiscipline existant = incidentDisciplineService.findById(id);
        incidentDisciplineService.deleteById(id);
        journalAuditService.tracer(utilisateurConnecte(), "SUPPRESSION_INCIDENT", "IncidentDiscipline", id,
                existant.getMotif(), null);
        return ResponseEntity.noContent().build();
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    private IncidentDiscipline toEntity(IncidentDisciplineDto dto) {
        IncidentDiscipline incident = new IncidentDiscipline();
        incident.setId(dto.id());
        eleveRepository.findById(dto.eleveId()).ifPresent(incident::setEleve);
        periodeRepository.findById(dto.periodeId()).ifPresent(incident::setPeriode);
        incident.setDate(dto.date());
        incident.setMotif(dto.motif());
        if (dto.saisiParId() != null) {
            utilisateurRepository.findById(dto.saisiParId()).ifPresent(incident::setSaisiPar);
        }
        incident.setDateSaisie(dto.dateSaisie() != null ? dto.dateSaisie() : LocalDateTime.now());
        return incident;
    }

    private IncidentDisciplineDto toDto(IncidentDiscipline incident) {
        return new IncidentDisciplineDto(incident.getId(), incident.getEleve().getId(), incident.getPeriode().getId(),
                incident.getDate(), incident.getMotif(),
                incident.getSaisiPar() != null ? incident.getSaisiPar().getId() : null, incident.getDateSaisie());
    }
}
