package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.DoublonDtos;
import com.gestionscolaire.dto.EleveDto;
import com.gestionscolaire.dto.SanteEleveDto;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.DoublonEleveService;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.service.SanteEleveService;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/eleves")
@RequiredArgsConstructor
public class EleveController {

    private final EleveService eleveService;
    private final UtilisateurRepository utilisateurRepository;
    private final StorageService storageService;
    private final JournalAuditService journalAuditService;
    private final DoublonEleveService doublonEleveService;
    private final SanteEleveService santeEleveService;
    private final org.springframework.beans.factory.ObjectProvider<com.gestionscolaire.security.ExtensionSecurite> extensionSecurite;

    /** Liste globale réservée au personnel - cf. COM-03 (un parent/élève ne doit pas pouvoir lister tous les élèves). */
    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize(
            "@roles.un('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE')")
    public Page<EleveDto> findAll(@RequestParam(required = false) StatutScolarite statut,
                                   @RequestParam(required = false) String q,
                                   @PageableDefault(size = 20) Pageable pageable) {
        // "Ses élèves" uniquement pour l'enseignant - cf. matrice de rôles (pas tous les élèves
        // de l'établissement). Les filtres statut/q ne s'appliquent qu'à la vue personnel complète.
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean estEnseignant = !com.gestionscolaire.security.RolesOuverts.ouvertParUnDroit() && authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ENSEIGNANT"));
        Page<Eleve> page;
        if (estEnseignant) {
            page = eleveService.findByEnseignantConnecte(pageable);
        } else if (statut != null) {
            page = eleveService.findByStatutScolarite(statut, pageable);
        } else if (q != null && !q.isBlank()) {
            page = eleveService.rechercherParNom(q, pageable);
        } else {
            page = eleveService.findAll(pageable);
        }
        boolean identite = identiteSeule();
        return page.map(e -> identite ? toDto(e).identite() : toDto(e));
    }

    /** L'enseignant et l'économe d'une école ne voient que le nom, la photo et la classe. */
    private boolean identiteSeule() {
        Utilisateur connecte = utilisateurConnecte();
        return connecte != null && extensionSecurite.getIfAvailable() != null && extensionSecurite.getIfAvailable().identiteSeule(connecte);
    }

    /** Corbeille : élèves soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    @GetMapping("/supprimes")
    public List<EleveDto> supprimes() {
        return eleveService.findSupprimes().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "@roles.un('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChild(#id, authentication)")
    public EleveDto findById(@PathVariable UUID id) {
        Eleve eleve = eleveService.findById(id);
        return identiteSeule() ? toDto(eleve).identite() : toDtoAvecEmail(eleve);
    }

    /** Recherche par matricule réservée au personnel - cf. COM-03 (sinon énumération triviale des élèves). */
    /** Dossier élève du compte ÉLÈVE actuellement connecté - cf. COM-03. */
    @GetMapping("/moi")
    public EleveDto moi() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        com.gestionscolaire.model.Utilisateur utilisateur = utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new com.gestionscolaire.exception.ResourceNotFoundException("Utilisateur introuvable."));
        return toDto(eleveService.findByUtilisateurId(utilisateur.getId()));
    }

    @GetMapping("/matricule/{matricule}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "@roles.un('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE')")
    public EleveDto findByMatricule(@PathVariable String matricule) {
        EleveDto dto = toDto(eleveService.findByMatricule(matricule));
        return identiteSeule() ? dto.identite() : dto;
    }

    /** Élèves déjà enregistrés qui ressemblent à celui-ci, même avec une autre orthographe - cf. INS-05. */
    @PostMapping("/doublons")
    public List<DoublonDtos.RessemblanceDto> doublons(@Valid @RequestBody DoublonDtos.RechercheDto dto) {
        return doublonEleveService.chercher(dto);
    }

    /** Même recherche pour toutes les lignes d'un fichier importé, dans leur ordre. */
    @PostMapping("/doublons/lot")
    public List<List<DoublonDtos.RessemblanceDto>> doublonsLot(@Valid @RequestBody DoublonDtos.LotDto dto) {
        return doublonEleveService.chercher(dto.recherches());
    }

    @GetMapping("/{id}/sante")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMINISTRATEUR')")
    public SanteEleveDto sante(@PathVariable UUID id) {
        return santeEleveService.lire(id);
    }

    @PutMapping("/{id}/sante")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMINISTRATEUR')")
    public SanteEleveDto enregistrerSante(@PathVariable UUID id, @Valid @RequestBody SanteEleveDto dto) {
        return santeEleveService.enregistrer(id, dto);
    }

    @PostMapping
    public ResponseEntity<EleveDto> create(@Valid @RequestBody EleveDto dto) {
        Eleve cree = eleveService.create(toEntity(dto), dto.email());
        journalAuditService.tracer(utilisateurConnecte(), "CREATION_ELEVE", "Eleve", cree.getId(),
                null, cree.getMatricule() + " " + cree.getNom() + " " + cree.getPrenom());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public EleveDto update(@PathVariable UUID id, @Valid @RequestBody EleveDto dto) {
        Eleve existant = eleveService.findById(id);
        String ancienneValeur = existant.getMatricule() + " " + existant.getNom() + " " + existant.getPrenom();
        Eleve miseAJour = eleveService.update(id, toEntity(dto), dto.email());
        journalAuditService.tracer(utilisateurConnecte(), "MODIFICATION_ELEVE", "Eleve", id,
                ancienneValeur, miseAJour.getMatricule() + " " + miseAJour.getNom() + " " + miseAJour.getPrenom());
        return toDto(miseAJour);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        Eleve existant = eleveService.findById(id);
        eleveService.deleteById(id);
        journalAuditService.tracer(utilisateurConnecte(), "SUPPRESSION_ELEVE", "Eleve", id,
                existant.getMatricule() + " " + existant.getNom() + " " + existant.getPrenom(), null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restaurer")
    public EleveDto restaurer(@PathVariable UUID id) {
        return toDto(eleveService.restaurer(id));
    }

    @PostMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EleveDto uploaderPhoto(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier, @RequestParam(defaultValue = "false") boolean forcer) {
        return toDto(eleveService.uploaderPhoto(id, fichier, forcer));
    }

    @GetMapping("/{id}/photo")
    @org.springframework.security.access.prepost.PreAuthorize(
            "@roles.un('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChild(#id, authentication)")
    public ResponseEntity<byte[]> telechargerPhoto(@PathVariable UUID id) {
        Eleve eleve = eleveService.findById(id);
        if (eleve.getPhoto() == null || eleve.getPhoto().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(eleve.getPhoto());
        MediaType type = eleve.getPhoto().toLowerCase().endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(contenu);
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return null;
        }
        return utilisateurRepository.findByLogin(authentication.getName()).orElse(null);
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    private Eleve toEntity(EleveDto dto) {
        Eleve e = new Eleve();
        e.setId(dto.id());
        e.setNom(dto.nom());
        e.setPrenom(dto.prenom());
        e.setDateNaissance(dto.dateNaissance());
        e.setLieuNaissance(dto.lieuNaissance());
        e.setSexe(dto.sexe());
        e.setAdresse(dto.adresse());
        e.setStatutScolarite(dto.statutScolarite() != null ? dto.statutScolarite() : StatutScolarite.EN_ATTENTE_DECISION);
        e.setStatutDossier(StatutDossier.EN_ATTENTE);
        e.setDateInscriptionInitiale(dto.dateInscriptionInitiale() != null ? dto.dateInscriptionInitiale() : java.time.LocalDate.now());
        e.setNombreRedoublements(dto.nombreRedoublements() != null ? dto.nombreRedoublements() : 0);
        e.setMatriculeOfficiel(vide(dto.matriculeOfficiel()));
        e.setNina(vide(dto.nina()));
        e.setNaissanceApproximative(Boolean.TRUE.equals(dto.naissanceApproximative()));
        if (e.isNaissanceApproximative()) {
            e.setDateNaissance(dto.dateNaissance().withDayOfYear(1));
        }
        e.setNationalite(vide(dto.nationalite()));
        e.setNomPere(vide(dto.nomPere()));
        e.setNomMere(vide(dto.nomMere()));
        e.setCommune(vide(dto.commune()));
        e.setAccordDonnees(dto.accordDonnees());
        e.setAccordPhoto(dto.accordPhoto());
        if (dto.accordDonnees() != null || dto.accordPhoto() != null) {
            LocalDate jour = dto.accordDate() != null ? dto.accordDate() : LocalDate.now();
            if (jour.isAfter(LocalDate.now())) {
                throw new com.gestionscolaire.exception.RegleGestionException("La date de l'accord ne peut pas être dans le futur.");
            }
            e.setAccordDate(jour);
            e.setAccordPar(vide(dto.accordPar()));
        }
        if (dto.utilisateurId() != null) {
            utilisateurRepository.findById(dto.utilisateurId()).ifPresent(e::setUtilisateur);
        }
        return e;
    }

    private EleveDto toDto(Eleve e) {
        return new EleveDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getDateNaissance(),
                e.getLieuNaissance(), e.getSexe(), e.getPhoto(), e.getAdresse(), e.getStatutScolarite(),
                e.getStatutDossier(), e.getDateInscriptionInitiale(),
                e.getUtilisateur() != null ? e.getUtilisateur().getId() : null, e.getNombreRedoublements(), null,
                e.getMatriculeOfficiel(), e.getNina(), e.isNaissanceApproximative(), e.getNationalite(), e.getNomPere(), e.getNomMere(), e.getCommune(),
                e.getAccordDonnees(), e.getAccordPhoto(), e.getAccordDate(), e.getAccordPar());
    }

    /**
     * Fiche d'un élève avec l'e-mail de son compte. Le compte est chargé à part : le lien
     * Eleve.utilisateur est paresseux et la session est déjà fermée ici (open-in-view: false) ;
     * les listes, elles, n'exposent pas l'e-mail pour ne pas charger un compte par ligne.
     */
    private EleveDto toDtoAvecEmail(Eleve e) {
        EleveDto dto = toDto(e);
        if (dto.utilisateurId() == null) {
            return dto;
        }
        String email = utilisateurRepository.findById(dto.utilisateurId()).map(Utilisateur::getEmail).orElse(null);
        return new EleveDto(dto.id(), dto.matricule(), dto.nom(), dto.prenom(), dto.dateNaissance(), dto.lieuNaissance(),
                dto.sexe(), dto.photo(), dto.adresse(), dto.statutScolarite(), dto.statutDossier(),
                dto.dateInscriptionInitiale(), dto.utilisateurId(), dto.nombreRedoublements(), email,
                dto.matriculeOfficiel(), dto.nina(), dto.naissanceApproximative(), dto.nationalite(), dto.nomPere(), dto.nomMere(), dto.commune(),
                dto.accordDonnees(), dto.accordPhoto(), dto.accordDate(), dto.accordPar());
    }
}
