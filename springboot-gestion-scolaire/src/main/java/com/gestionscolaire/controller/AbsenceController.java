package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.AbsenceDto;
import com.gestionscolaire.dto.AlerteAssiduiteDto;
import com.gestionscolaire.dto.AppelDto;
import com.gestionscolaire.dto.LigneRecapitulatifAssiduiteDto;
import com.gestionscolaire.service.AlerteAssiduite;
import com.gestionscolaire.service.LigneRecapitulatifAssiduite;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.enums.TypeMotifAbsence;
import com.gestionscolaire.service.AppelEntree;
import com.gestionscolaire.repository.CreneauEdtRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.service.AbsenceService;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/absences")
@RequiredArgsConstructor
public class AbsenceController {

    private final AbsenceService absenceService;
    private final EleveRepository eleveRepository;
    private final CreneauEdtRepository creneauEdtRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EnseignantRepository enseignantRepository;
    private final SalleRepository salleRepository;
    private final StorageService storageService;
    private final JournalAuditService journalAuditService;

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildAbsence(#id, authentication)")
    public AbsenceDto findById(@PathVariable UUID id) {
        return toDto(absenceService.findById(id));
    }

    @GetMapping("/eleve/{eleveId}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId)) "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public Page<AbsenceDto> historiqueEleve(@PathVariable UUID eleveId,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
                                             @PageableDefault(size = 20) Pageable pageable) {
        return absenceService.historiqueEleve(eleveId, debut, fin, pageable).map(this::toDto);
    }

    @GetMapping("/eleve/{eleveId}/taux-assiduite")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId)) "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public double tauxAssiduite(@PathVariable UUID eleveId, @RequestParam long nombreTotalCreneauxPeriode) {
        return absenceService.tauxAssiduite(eleveId, nombreTotalCreneauxPeriode);
    }

    /** Compare les absences/retards non justifiés d'un élève sur une période aux seuils d'alerte paramétrés - cf. ABS-05. */
    @GetMapping("/eleve/{eleveId}/alerte")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId)) "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public AlerteAssiduiteDto alerteAssiduite(@PathVariable UUID eleveId,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        AlerteAssiduite a = absenceService.evaluerAlerte(eleveId, debut, fin);
        return new AlerteAssiduiteDto(a.absencesNonJustifiees(), a.retardsNonJustifies(),
                a.seuilAbsencesNonJustifiees(), a.seuilRetardsNonJustifies(), a.alerteAbsences(), a.alerteRetards());
    }

    /** État récapitulatif d'assiduité d'un élève sur une période (mensuelle, trimestrielle, annuelle...) - cf. ABS-07. */
    @GetMapping("/eleve/{eleveId}/recapitulatif")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId)) "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public LigneRecapitulatifAssiduiteDto recapitulatifEleve(@PathVariable UUID eleveId,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return toLigneRecapitulatifDto(absenceService.genererRecapitulatifEleve(eleveId, debut, fin));
    }

    /** État récapitulatif d'assiduité de chaque élève d'une classe sur une période - cf. ABS-07. */
    @GetMapping("/classe/{classeId}/recapitulatif")
    public List<LigneRecapitulatifAssiduiteDto> recapitulatifClasse(@PathVariable UUID classeId,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return absenceService.genererRecapitulatifClasse(classeId, debut, fin).stream()
                .map(this::toLigneRecapitulatifDto).toList();
    }

    /** PDF de l'état récapitulatif d'assiduité d'un élève sur une période - cf. ABS-07. */
    @GetMapping(value = "/eleve/{eleveId}/recapitulatif/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId)) "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public ResponseEntity<byte[]> recapitulatifElevePdf(@PathVariable UUID eleveId,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        byte[] pdf = absenceService.genererRecapitulatifElevePdf(eleveId, debut, fin);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"etat-assiduite-eleve.pdf\"")
                .body(pdf);
    }

    /** PDF de l'état récapitulatif d'assiduité d'une classe sur une période - cf. ABS-07. */
    @GetMapping(value = "/classe/{classeId}/recapitulatif/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> recapitulatifClassePdf(@PathVariable UUID classeId,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        byte[] pdf = absenceService.genererRecapitulatifClassePdf(classeId, debut, fin);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"etat-assiduite-classe.pdf\"")
                .body(pdf);
    }

    private LigneRecapitulatifAssiduiteDto toLigneRecapitulatifDto(LigneRecapitulatifAssiduite l) {
        return new LigneRecapitulatifAssiduiteDto(l.eleveId(), l.matricule(), l.nom(), l.prenom(),
                l.absencesJustifiees(), l.absencesNonJustifiees(), l.retardsJustifies(), l.retardsNonJustifies(),
                l.tauxAssiduite(), l.alerteAbsences(), l.alerteRetards());
    }

    @PostMapping
    public ResponseEntity<AbsenceDto> enregistrer(@Valid @RequestBody AbsenceDto dto) {
        Absence enregistree = absenceService.enregistrer(toEntity(dto));
        journalAuditService.tracer(utilisateurConnecte(), "CREATION_ABSENCE", "Absence", enregistree.getId(),
                null, enregistree.getType() + " " + enregistree.getDate());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(enregistree));
    }

    /** Corrige une absence/retard élève déjà saisie (date, type, motif) - cf. ABS-03. */
    @PutMapping("/{id}")
    public AbsenceDto corriger(@PathVariable UUID id, @Valid @RequestBody AbsenceDto dto) {
        Absence existante = absenceService.findById(id);
        String ancienneValeur = existante.getType() + " " + existante.getDate();
        Absence corrigee = absenceService.corriger(id, dto.date(), dto.type(), dto.typeMotif(), dto.motif());
        journalAuditService.tracer(utilisateurConnecte(), "MODIFICATION_ABSENCE", "Absence", id,
                ancienneValeur, corrigee.getType() + " " + corrigee.getDate());
        return toDto(corrigee);
    }

    /** Justifie une absence/retard élève avec un motif catégorisé (maladie, autorisation, sans motif) - cf. ABS-04. */
    @PostMapping("/{id}/justifier")
    public AbsenceDto justifier(@PathVariable UUID id, @RequestParam TypeMotifAbsence typeMotif,
                                 @RequestParam(required = false) String motif) {
        Absence justifiee = absenceService.justifier(id, typeMotif, motif);
        journalAuditService.tracer(utilisateurConnecte(), "JUSTIFICATION_ABSENCE", "Absence", id,
                null, typeMotif + (motif != null ? " - " + motif : ""));
        return toDto(justifiee);
    }

    /** Ajoute/remplace la pièce jointe justificative (certificat médical, autorisation...) d'une absence - cf. ABS-04. */
    @PostMapping(value = "/{id}/justificatif", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AbsenceDto ajouterJustificatif(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(absenceService.ajouterJustificatif(id, fichier));
    }

    /** Télécharge la pièce jointe justificative d'une absence - cf. ABS-04/COM-03. */
    @GetMapping("/{id}/justificatif")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildAbsence(#id, authentication)")
    public ResponseEntity<byte[]> telechargerJustificatif(@PathVariable UUID id) {
        Absence absence = absenceService.findById(id);
        if (absence.getDocumentJustificatif() == null) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(absence.getDocumentJustificatif());
        return ResponseEntity.ok()
                .contentType(typeMedia(absence.getDocumentJustificatif()))
                .header("Content-Disposition", "inline; filename=\"" + absence.getNomFichierJustificatif() + "\"")
                .body(contenu);
    }

    private MediaType typeMedia(String chemin) {
        String c = chemin.toLowerCase();
        if (c.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (c.endsWith(".png")) return MediaType.IMAGE_PNG;
        return MediaType.IMAGE_JPEG;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        Absence existante = absenceService.findById(id);
        absenceService.deleteById(id);
        journalAuditService.tracer(utilisateurConnecte(), "SUPPRESSION_ABSENCE", "Absence", id,
                existante.getType() + " " + existante.getDate(), null);
        return ResponseEntity.noContent().build();
    }

    /** Tuteurs notifiables (compte lié) des élèves de la classe - pour notifier manuellement après une modification ponctuelle (cf. EDT-06). */
    @GetMapping("/classe/{classeId}/destinataires")
    public List<DestinataireDto> destinatairesClasse(@PathVariable UUID classeId) {
        return absenceService.findDestinatairesClasse(classeId).stream()
                .map(u -> new DestinataireDto(u.getId(), u.getNom(), u.getPrenom()))
                .toList();
    }

    public record DestinataireDto(UUID utilisateurId, String nom, String prenom) {}

    /** Modifications ponctuelles (absence enseignant / remplacement / déplacement) d'une classe - cf. EDT-06. */
    @GetMapping("/classe/{classeId}/modifications-ponctuelles")
    public List<AbsenceDto> modificationsPonctuellesClasse(@PathVariable UUID classeId,
                                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return absenceService.findModificationsPonctuellesClasse(classeId, debut, fin).stream().map(this::toDto).toList();
    }

    /** Déclare l'absence d'un enseignant sur une occurrence précise (créneau + date) - cf. EDT-06. */
    @PostMapping("/enseignant")
    public ResponseEntity<AbsenceDto> declarerAbsenceEnseignant(@Valid @RequestBody AbsenceDto dto) {
        Absence declaree = absenceService.declarerAbsenceEnseignant(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(declaree));
    }

    /** Affecte un enseignant remplaçant à une absence enseignant déjà déclarée - cf. EDT-06. */
    @PostMapping("/{id}/remplacant")
    public AbsenceDto affecterRemplacant(@PathVariable UUID id, @RequestParam UUID enseignantRemplacantId) {
        return toDto(absenceService.affecterRemplacant(id, enseignantRemplacantId));
    }

    /** Déplace une occurrence précise d'un cours vers une nouvelle date/heure/salle - cf. EDT-06. */
    @PostMapping("/deplacement")
    public ResponseEntity<AbsenceDto> deplacerCours(@Valid @RequestBody AbsenceDto dto) {
        Absence deplacee = absenceService.deplacerCours(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(deplacee));
    }

    /** Appel déjà enregistré (absents/retards) pour un créneau et une date - cf. ABS-01. */
    @GetMapping("/appel")
    public List<AbsenceDto> appelExistant(@RequestParam UUID creneauId,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return absenceService.findAppelExistant(creneauId, date).stream().map(this::toDto).toList();
    }

    /** Enregistre l'appel (absents/retards) d'une classe pour un créneau/date - cf. ABS-01. */
    @PostMapping("/appel")
    public List<AbsenceDto> enregistrerAppel(@Valid @RequestBody AppelDto dto) {
        List<AppelEntree> entrees = dto.absents().stream()
                .map(e -> new AppelEntree(e.eleveId(), e.type(), e.motif()))
                .toList();
        return absenceService.enregistrerAppel(dto.classeId(), dto.creneauId(), dto.date(), dto.saisiParId(), entrees)
                .stream().map(this::toDto).toList();
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    private Absence toEntity(AbsenceDto dto) {
        Absence a = new Absence();
        a.setId(dto.id());
        if (dto.eleveId() != null) {
            eleveRepository.findById(dto.eleveId()).ifPresent(a::setEleve);
        }
        if (dto.creneauId() != null) {
            creneauEdtRepository.findById(dto.creneauId()).ifPresent(a::setCreneau);
        }
        a.setDate(dto.date());
        a.setType(dto.type());
        a.setStatutJustification(dto.statutJustification());
        a.setMotif(dto.motif());
        a.setTypeMotif(dto.typeMotif());
        a.setDocumentJustificatif(dto.documentJustificatif());
        a.setNomFichierJustificatif(dto.nomFichierJustificatif());
        if (dto.saisiParId() != null) {
            utilisateurRepository.findById(dto.saisiParId()).ifPresent(a::setSaisiPar);
        }
        a.setDateSaisie(dto.dateSaisie() != null ? dto.dateSaisie() : LocalDateTime.now());
        if (dto.enseignantId() != null) {
            enseignantRepository.findById(dto.enseignantId()).ifPresent(a::setEnseignant);
        }
        if (dto.enseignantRemplacantId() != null) {
            enseignantRepository.findById(dto.enseignantRemplacantId()).ifPresent(a::setEnseignantRemplacant);
        }
        a.setNouvelleDate(dto.nouvelleDate());
        a.setNouvelHeureDebut(dto.nouvelHeureDebut());
        a.setNouvelHeureFin(dto.nouvelHeureFin());
        if (dto.nouvelleSalleId() != null) {
            salleRepository.findById(dto.nouvelleSalleId()).ifPresent(a::setNouvelleSalle);
        }
        return a;
    }

    private AbsenceDto toDto(Absence a) {
        return new AbsenceDto(a.getId(), a.getEleve() != null ? a.getEleve().getId() : null,
                a.getCreneau() != null ? a.getCreneau().getId() : null,
                a.getDate(), a.getType(), a.getStatutJustification(), a.getMotif(), a.getTypeMotif(),
                a.getDocumentJustificatif(), a.getNomFichierJustificatif(),
                a.getSaisiPar() != null ? a.getSaisiPar().getId() : null, a.getDateSaisie(),
                a.getEnseignant() != null ? a.getEnseignant().getId() : null,
                a.getEnseignantRemplacant() != null ? a.getEnseignantRemplacant().getId() : null,
                a.getNouvelleDate(), a.getNouvelHeureDebut(), a.getNouvelHeureFin(),
                a.getNouvelleSalle() != null ? a.getNouvelleSalle().getId() : null);
    }
}
