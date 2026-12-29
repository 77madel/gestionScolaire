package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.AppreciationDto;
import com.gestionscolaire.dto.BulletinDto;
import com.gestionscolaire.dto.BulletinGenerationNiveauResultatDto;
import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.service.BulletinService;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * genererBulletin calcule automatiquement moyenne générale, rang et taux d'assiduité
 * à partir des modules Notes et Absences - cf. NOT-06/NOT-07. publier() verrouille le
 * bulletin ; regenererNouvelleVersion() est l'unique moyen de corriger un bulletin déjà
 * publié (jamais de modification directe - cf. règles de gestion).
 */
@RestController
@RequestMapping("/api/bulletins")
@RequiredArgsConstructor
public class BulletinController {

    private final BulletinService bulletinService;
    private final StorageService storageService;
    private final JournalAuditService journalAuditService;
    private final UtilisateurRepository utilisateurRepository;
    private final SecurityService securityService;

    /**
     * Un bulletin déjà PUBLIÉ est officiellement délivré : chaque téléchargement est donc une
     * demande de duplicata, tracée dans le journal d'audit (qui, quand) - cf. NOT-08.
     */
    @GetMapping("/{id}/pdf")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildBulletin(#id, authentication)")
    public ResponseEntity<byte[]> telechargerPdf(@PathVariable UUID id) {
        Bulletin bulletin = bulletinService.findById(id);
        if (bulletin.getFichierPdf() == null || bulletin.getFichierPdf().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        if (bulletin.getStatut() == StatutBulletin.PUBLIE) {
            journalAuditService.tracer(utilisateurConnecte(), "DUPLICATA_BULLETIN", "Bulletin", id, null,
                    "Téléchargement du bulletin de " + bulletin.getEleve().getNom() + " " + bulletin.getEleve().getPrenom());
        }
        byte[] pdf = storageService.lire(bulletin.getFichierPdf());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"bulletin-" + bulletin.getEleve().getMatricule() + ".pdf\"")
                .body(pdf);
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildBulletin(#id, authentication)")
    public BulletinDto findById(@PathVariable UUID id) {
        return toDto(bulletinService.findById(id));
    }

    /** Corbeille : bulletins soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    @GetMapping("/supprimes")
    public List<BulletinDto> supprimes() {
        return bulletinService.findSupprimes().stream().map(this::toDto).toList();
    }

    @GetMapping("/eleve/{eleveId}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.recoitLesBulletins(#eleveId, authentication)")
    public Page<BulletinDto> findByEleve(@PathVariable UUID eleveId, @PageableDefault(size = 20) Pageable pageable) {
        // Un élève/parent ne voit que les bulletins déjà publiés par l'administration - cf. COM-03 ;
        // un brouillon (moyenne/appréciations encore provisoires) ne lui est jamais exposé.
        boolean doitFiltrerAuxPublies = securityService.estEleveOuParent(SecurityContextHolder.getContext().getAuthentication());
        Page<Bulletin> bulletins = doitFiltrerAuxPublies
                ? bulletinService.findByElevePublies(eleveId, pageable)
                : bulletinService.findByEleve(eleveId, pageable);
        return bulletins.map(this::toDto);
    }

    /** Classement complet d'une classe : réservé au personnel - cf. COM-03 (un élève/parent ne doit pas voir les moyennes des autres). */
    @GetMapping("/classement")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE')")
    public List<BulletinDto> classementClasse(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return bulletinService.classementClasse(classeId, periodeId).stream().map(this::toDto).toList();
    }

    @PostMapping("/generer")
    public ResponseEntity<BulletinDto> generer(@RequestParam UUID eleveId, @RequestParam UUID classeId,
                                                @RequestParam UUID periodeId) {
        Bulletin bulletin = bulletinService.genererBulletin(eleveId, classeId, periodeId);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(bulletin));
    }

    /** Génère en une fois le bulletin de chaque élève validé de la classe qui n'en a pas déjà pour cette période. */
    @PostMapping("/generer-masse")
    public List<BulletinDto> genererPourClasse(@RequestParam UUID classeId, @RequestParam UUID periodeId) {
        return bulletinService.genererPourClasse(classeId, periodeId).stream().map(this::toDto).toList();
    }

    /**
     * Génère en une fois les bulletins de toutes les classes d'un niveau pour cette période -
     * cf. NOT-08. Le résultat détaille, classe par classe, le nombre de bulletins générés ou
     * l'erreur rencontrée (une classe en échec n'empêche pas les autres).
     */
    @PostMapping("/generer-masse-niveau")
    public List<BulletinGenerationNiveauResultatDto> genererPourNiveau(@RequestParam UUID niveauId,
                                                                        @RequestParam UUID periodeId) {
        return bulletinService.genererPourNiveau(niveauId, periodeId);
    }

    @PostMapping("/{id}/publier")
    public BulletinDto publier(@PathVariable UUID id) {
        return toDto(bulletinService.publier(id));
    }

    /** Appréciation générale du conseil de classe, réservée au professeur principal de la classe - cf. NOT-04. */
    @PutMapping("/{id}/appreciation-generale")
    public BulletinDto saisirAppreciationGenerale(@PathVariable UUID id, @RequestBody AppreciationDto dto) {
        return toDto(bulletinService.saisirAppreciationGenerale(id, dto.appreciation()));
    }

    @PostMapping("/{id}/nouvelle-version")
    public ResponseEntity<BulletinDto> nouvelleVersion(@PathVariable UUID id) {
        Bulletin nouveau = bulletinService.regenererNouvelleVersion(id);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(nouveau));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        bulletinService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restaurer")
    public BulletinDto restaurer(@PathVariable UUID id) {
        return toDto(bulletinService.restaurer(id));
    }

    private BulletinDto toDto(Bulletin b) {
        return new BulletinDto(b.getId(), b.getEleve().getId(), b.getClasse().getId(), b.getPeriode().getId(),
                b.getMoyenneGenerale(), b.getRang(), b.getTauxAssiduite(), b.getNoteConduite(), b.getAppreciationGenerale(),
                b.getDecisionConseil(), b.getDecisionConseilFinale(), b.getStatut(), b.getVersion(), b.getDateGeneration(), b.getFichierPdf());
    }
}
