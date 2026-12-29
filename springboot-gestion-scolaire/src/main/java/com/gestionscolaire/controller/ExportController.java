package com.gestionscolaire.controller;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.excel.ListeElevesExcelGenerator;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.pdf.FicheChargePdfGenerator;
import com.gestionscolaire.pdf.ListeElevesPdfGenerator;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Export de documents PDF/Excel : liste des élèves inscrits (filtrable par classe, niveau,
 * statut) et fiche de charge horaire d'un enseignant - cf. CLS-08. Porte sur l'année scolaire
 * active ; aucune année active configurée empêche l'export.
 */
@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
public class ExportController {

    private final InscriptionRepository inscriptionRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final EnseignantRepository enseignantRepository;
    private final AffectationEnseignantRepository affectationEnseignantRepository;

    @GetMapping("/eleves/pdf")
    public ResponseEntity<byte[]> exporterPdf(@RequestParam(required = false) UUID classeId,
                                               @RequestParam(required = false) UUID niveauId,
                                               @RequestParam(required = false) StatutScolarite statut,
                                               @RequestParam(required = false) com.gestionscolaire.model.enums.Sexe sexe,
                                               @RequestParam(required = false) com.gestionscolaire.model.enums.StatutDossier dossier) {
        List<Inscription> inscriptions = rechercher(classeId, niveauId, statut, sexe, dossier);
        byte[] pdf = ListeElevesPdfGenerator.generer(inscriptions, "Liste des élèves inscrits");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"liste-eleves-" + nomFichier() + ".pdf\"")
                .body(pdf);
    }

    @GetMapping("/eleves/excel")
    public ResponseEntity<byte[]> exporterExcel(@RequestParam(required = false) UUID classeId,
                                                 @RequestParam(required = false) UUID niveauId,
                                                 @RequestParam(required = false) StatutScolarite statut,
                                               @RequestParam(required = false) com.gestionscolaire.model.enums.Sexe sexe,
                                               @RequestParam(required = false) com.gestionscolaire.model.enums.StatutDossier dossier) {
        List<Inscription> inscriptions = rechercher(classeId, niveauId, statut, sexe, dossier);
        byte[] excel = ListeElevesExcelGenerator.generer(inscriptions);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"liste-eleves-" + nomFichier() + ".xlsx\"")
                .body(excel);
    }

    /** Fiche de charge horaire d'un enseignant (classes, matières, volumes horaires, total) - cf. CLS-08. */
    @GetMapping("/enseignants/{enseignantId}/fiche-charge/pdf")
    public ResponseEntity<byte[]> exporterFicheCharge(@PathVariable UUID enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", enseignantId));
        AnneeScolaire anneeActive = anneeScolaireRepository
                .findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, TenantContext.get())
                .orElse(null);
        List<AffectationEnseignant> affectations = anneeActive != null
                ? affectationEnseignantRepository.findByEnseignantIdAndAnneeScolaireId(enseignantId, anneeActive.getId())
                : List.of();

        byte[] pdf = FicheChargePdfGenerator.generer(enseignant, anneeActive, affectations);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"fiche-charge-" + enseignant.getMatriculeEnseignant() + ".pdf\"")
                .body(pdf);
    }

    private List<Inscription> rechercher(UUID classeId, UUID niveauId, StatutScolarite statut,
                                         com.gestionscolaire.model.enums.Sexe sexe, com.gestionscolaire.model.enums.StatutDossier dossier) {
        AnneeScolaire anneeActive = anneeScolaireRepository
                .findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Aucune année scolaire active n'est configurée."));
        return inscriptionRepository.rechercherPourExport(anneeActive.getId(), classeId, niveauId, statut, sexe, dossier);
    }

    private String nomFichier() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }
}
