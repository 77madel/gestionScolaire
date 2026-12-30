package com.gestionscolaire.controller;

import com.gestionscolaire.dto.DevoirEleveDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Devoir;
import com.gestionscolaire.model.DevoirSoumission;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.DevoirSoumissionRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.DevoirService;
import com.gestionscolaire.service.DevoirSoumissionService;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.util.FichierUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Espace élève "Devoirs" : devoirs de la classe de l'élève connecté (inscription VALIDE, année
 * active), fusionnés avec sa propre soumission le cas échéant, et dépôt/re-dépôt de réponse.
 */
@RestController
@RequestMapping("/api/espace-eleve/devoirs")
@RequiredArgsConstructor
public class EspaceEleveDevoirController {

    private final DevoirService devoirService;
    private final DevoirSoumissionService devoirSoumissionService;
    private final DevoirSoumissionRepository devoirSoumissionRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EleveRepository eleveRepository;
    private final StorageService storageService;

    @GetMapping
    @PreAuthorize("hasRole('ELEVE')")
    public List<DevoirEleveDto> findMesDevoirs() {
        Utilisateur utilisateur = utilisateurConnecte();
        List<Devoir> devoirs = devoirService.findPourEleveConnecte(utilisateur.getId());
        var eleve = eleveRepository.findByUtilisateurId(utilisateur.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Aucun dossier élève n'est lié à ce compte."));
        return devoirs.stream().map(d -> toDto(d, devoirSoumissionRepository.findByDevoirIdAndEleveId(d.getId(), eleve.getId()))).toList();
    }

    @PostMapping(value = "/{devoirId}/soumettre", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ELEVE')")
    public DevoirEleveDto soumettre(@PathVariable UUID devoirId, @RequestParam MultipartFile fichier) {
        Utilisateur utilisateur = utilisateurConnecte();
        devoirService.findPourEleve(devoirId, utilisateur.getId());
        DevoirSoumission soumission = devoirSoumissionService.soumettre(devoirId, utilisateur.getId(), fichier);
        return toDto(soumission.getDevoir(), Optional.of(soumission));
    }

    /** Téléchargement du fichier de consignes du devoir (protégé par JWT uniquement, comme les autres fichiers pédagogiques). */
    @GetMapping("/{devoirId}/fichier-consigne")
    @PreAuthorize("hasRole('ELEVE')")
    public ResponseEntity<byte[]> telechargerConsigne(@PathVariable UUID devoirId) {
        Devoir devoir = devoirService.findPourEleve(devoirId, utilisateurConnecte().getId());
        if (devoir.getFichierConsigne() == null) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(devoir.getFichierConsigne());
        return ResponseEntity.ok()
                .contentType(FichierUtil.typeMedia(devoir.getFichierConsigne()))
                .header("Content-Disposition", "inline; filename=\"" + devoir.getNomFichierConsigne() + "\"")
                .body(contenu);
    }

    /** Téléchargement de sa propre réponse déjà soumise - jamais celle d'un autre élève. */
    @GetMapping("/soumissions/{soumissionId}/fichier-reponse")
    @PreAuthorize("hasRole('ELEVE')")
    public ResponseEntity<byte[]> telechargerReponse(@PathVariable UUID soumissionId) {
        DevoirSoumission soumission = verifierProprieteSoumission(soumissionId);
        byte[] contenu = storageService.lire(soumission.getFichierReponse());
        return ResponseEntity.ok()
                .contentType(FichierUtil.typeMedia(soumission.getFichierReponse()))
                .header("Content-Disposition", "inline; filename=\"" + soumission.getNomFichierReponse() + "\"")
                .body(contenu);
    }

    /** Téléchargement du fichier corrigé déposé par l'enseignant pour sa propre soumission. */
    @GetMapping("/soumissions/{soumissionId}/fichier-corrige")
    @PreAuthorize("hasRole('ELEVE')")
    public ResponseEntity<byte[]> telechargerCorrige(@PathVariable UUID soumissionId) {
        DevoirSoumission soumission = verifierProprieteSoumission(soumissionId);
        if (soumission.getFichierCorrige() == null) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(soumission.getFichierCorrige());
        return ResponseEntity.ok()
                .contentType(FichierUtil.typeMedia(soumission.getFichierCorrige()))
                .header("Content-Disposition", "inline; filename=\"" + soumission.getNomFichierCorrige() + "\"")
                .body(contenu);
    }

    private DevoirSoumission verifierProprieteSoumission(UUID soumissionId) {
        Utilisateur utilisateur = utilisateurConnecte();
        var eleve = eleveRepository.findByUtilisateurId(utilisateur.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Aucun dossier élève n'est lié à ce compte."));
        DevoirSoumission soumission = devoirSoumissionService.findById(soumissionId);
        if (!soumission.getEleve().getId().equals(eleve.getId())) {
            throw new AccessDeniedException("Vous ne pouvez consulter que vos propres soumissions.");
        }
        return soumission;
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable."));
    }

    private DevoirEleveDto toDto(Devoir d, Optional<DevoirSoumission> soumissionOpt) {
        DevoirSoumission s = soumissionOpt.orElse(null);
        return new DevoirEleveDto(
                d.getId(), d.getTitre(), d.getConsignes(), d.getMatiere().getLibelle(),
                d.getEnseignant().getPrenom() + " " + d.getEnseignant().getNom(),
                d.getDateCreation(), d.getDateLimite(), d.getFichierConsigne() != null,
                s != null ? s.getId() : null,
                s != null ? s.getDateSoumission() : null,
                s != null ? s.getNomFichierReponse() : null,
                s != null ? s.getStatut() : null,
                s != null ? s.getNote() : null,
                s != null ? s.getAppreciation() : null,
                s != null && s.getFichierCorrige() != null
        );
    }
}
