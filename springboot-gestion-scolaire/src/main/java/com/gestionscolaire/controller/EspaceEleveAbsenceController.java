package com.gestionscolaire.controller;

import com.gestionscolaire.dto.AbsenceEleveDto;
import com.gestionscolaire.dto.ResumeAbsencesDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Absence;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutJustification;
import com.gestionscolaire.model.enums.TypeMotifAbsence;
import com.gestionscolaire.repository.AbsenceRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Espace élève/parent "Journal d'absences" : absences de l'élève connecté, ou de l'enfant choisi
 * (?eleveId=) pour un compte PARENT (un parent peut avoir plusieurs enfants, cf. mon-espace).
 */
@RestController
@RequestMapping("/api/espace-eleve/absences")
@RequiredArgsConstructor
public class EspaceEleveAbsenceController {

    private static final DateTimeFormatter FORMAT_HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final AbsenceRepository absenceRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EleveRepository eleveRepository;
    private final TuteurRepository tuteurRepository;
    private final PeriodeRepository periodeRepository;
    private final com.gestionscolaire.absences.SuiviAbsencesService suivi;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ELEVE','PARENT')")
    public List<AbsenceEleveDto> findMesAbsences(@RequestParam(required = false) UUID eleveId,
                                                  @RequestParam(required = false) UUID matiereId,
                                                  @RequestParam(required = false) UUID periodeId) {
        Utilisateur utilisateur = utilisateurConnecte();
        UUID cibleEleveId = resoudreEleveCible(utilisateur, eleveId);
        Periode periode = periodeId != null ? periodeRepository.findById(periodeId)
                .orElseThrow(() -> new ResourceNotFoundException("Période", periodeId)) : null;

        return absenceRepository.findByEleveIdOrderByDateDesc(cibleEleveId).stream()
                .filter(a -> matiereId == null || (a.getCreneau() != null && matiereId.equals(a.getCreneau().getMatiere().getId())))
                .filter(a -> periode == null || !a.getDate().isBefore(periode.getDateDebut()) && !a.getDate().isAfter(periode.getDateFin()))
                .map(this::toDto)
                .toList();
    }

    /** Le parent explique une absence, avec une photo s'il en a une. */
    @PostMapping("/{id}/justificatif")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('PARENT')")
    public void justifier(@PathVariable UUID id, @RequestParam UUID eleveId, @RequestParam TypeMotifAbsence typeMotif, @RequestParam(required = false) String motif,
                          @RequestParam(required = false) MultipartFile fichier) {
        if (motif != null && motif.length() > 255) {
            throw new com.gestionscolaire.exception.RegleGestionException("L'explication ne doit pas dépasser 255 caractères.");
        }
        suivi.recevoir(resoudreEleveCible(utilisateurConnecte(), eleveId), id, typeMotif, motif, fichier);
    }

    @GetMapping("/resume")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ELEVE','PARENT')")
    public ResumeAbsencesDto resume(@RequestParam(required = false) UUID eleveId) {
        Utilisateur utilisateur = utilisateurConnecte();
        UUID cibleEleveId = resoudreEleveCible(utilisateur, eleveId);

        List<Absence> absences = absenceRepository.findByEleveIdOrderByDateDesc(cibleEleveId);
        long justifiees = absences.stream().filter(a -> a.getStatutJustification() == StatutJustification.JUSTIFIE).count();
        long nonJustifiees = absences.size() - justifiees;

        Map<String, Long> totalParMatiere = new LinkedHashMap<>();
        for (Absence a : absences) {
            String matiere = a.getCreneau() != null ? a.getCreneau().getMatiere().getLibelle() : "Non précisé";
            totalParMatiere.merge(matiere, 1L, Long::sum);
        }

        return new ResumeAbsencesDto(absences.size(), justifiees, nonJustifiees, totalParMatiere);
    }

    private UUID resoudreEleveCible(Utilisateur utilisateur, UUID eleveIdDemande) {
        var propreDossier = eleveRepository.findByUtilisateurId(utilisateur.getId());
        if (propreDossier.isPresent()) {
            return propreDossier.get().getId();
        }
        if (eleveIdDemande == null) {
            throw new IllegalArgumentException("Le paramètre eleveId est obligatoire pour un compte parent.");
        }
        if (!tuteurRepository.existsByEleveIdAndUtilisateurId(eleveIdDemande, utilisateur.getId())) {
            throw new AccessDeniedException("Cet élève n'est pas rattaché à votre compte.");
        }
        return eleveIdDemande;
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable."));
    }

    private AbsenceEleveDto toDto(Absence a) {
        UUID matiereId = a.getCreneau() != null ? a.getCreneau().getMatiere().getId() : null;
        String matiere = a.getCreneau() != null ? a.getCreneau().getMatiere().getLibelle() : null;
        String creneauLibelle = a.getCreneau() != null
                ? a.getCreneau().getHeureDebut().format(FORMAT_HEURE) + " - " + a.getCreneau().getHeureFin().format(FORMAT_HEURE)
                : null;
        String enseignant = a.getCreneau() != null
                ? a.getCreneau().getEnseignant().getPrenom() + " " + a.getCreneau().getEnseignant().getNom()
                : null;
        return new AbsenceEleveDto(a.getId(), a.getDate(), matiereId, matiere, creneauLibelle, enseignant,
                a.getType(), a.getStatutJustification(), a.getMotif(), a.getDateSaisie(),
                a.getStatutJustification() == StatutJustification.JUSTIFIE);
    }
}
