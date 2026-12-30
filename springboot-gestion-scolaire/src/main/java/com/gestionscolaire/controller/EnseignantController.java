package com.gestionscolaire.controller;

import org.springframework.data.web.PageableDefault;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.EnseignantCreationDto;
import com.gestionscolaire.dto.EnseignantDto;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.EnseignantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.gestionscolaire.security.SecurityService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/enseignants")
@RequiredArgsConstructor
public class EnseignantController {

    private final SecurityService securityService;
    private final EnseignantService enseignantService;
    private final UtilisateurRepository utilisateurRepository;

    @GetMapping
    public Page<EnseignantDto> findAll(@RequestParam(required = false) String q,
                                        @PageableDefault(size = 20) Pageable pageable) {
        Page<Enseignant> page = (q != null && !q.isBlank())
                ? enseignantService.rechercherParNom(q, pageable)
                : enseignantService.findAll(pageable);
        return page.map(this::toDto);
    }

    @GetMapping("/{id}")
    public EnseignantDto findById(@PathVariable UUID id) {
        return toDto(enseignantService.findById(id));
    }

    @GetMapping("/matricule/{matricule}")
    public EnseignantDto findByMatricule(@PathVariable String matricule) {
        return toDto(enseignantService.findByMatricule(matricule));
    }

    /** Résout l'enseignant lié à un compte utilisateur - sert à afficher "mes cours du jour" (cf. ABS-01). */
    @GetMapping("/par-utilisateur/{utilisateurId}")
    public EnseignantDto findByUtilisateur(@PathVariable UUID utilisateurId) {
        return toDto(enseignantService.findByUtilisateurId(utilisateurId));
    }

    @PostMapping
    public ResponseEntity<EnseignantDto> create(@Valid @RequestBody EnseignantDto dto) {
        Enseignant cree = enseignantService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    /**
     * Crée la fiche enseignant et son compte de connexion (rôle ENSEIGNANT) ensemble - sinon rien
     * ne relie jamais les deux (cf. docs/BUGS.md).
     */
    @PostMapping("/creer-avec-compte")
    public ResponseEntity<EnseignantDto> creerAvecCompte(@Valid @RequestBody EnseignantCreationDto dto) {
        Enseignant cree = enseignantService.creerAvecCompte(toEntity(dto.enseignant()));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public EnseignantDto update(@PathVariable UUID id, @Valid @RequestBody EnseignantDto dto) {
        return toDto(enseignantService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        enseignantService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Enseignant toEntity(EnseignantDto dto) {
        Enseignant e = new Enseignant();
        e.setId(dto.id());
        if (dto.utilisateurId() != null) {
            utilisateurRepository.findById(dto.utilisateurId()).ifPresent(e::setUtilisateur);
        }
        e.setMatriculeEnseignant(dto.matriculeEnseignant());
        e.setNom(dto.nom());
        e.setPrenom(dto.prenom());
        e.setSpecialite(dto.specialite());
        e.setTelephone(dto.telephone());
        e.setEmail(dto.email());
        e.setDateEmbauche(dto.dateEmbauche());
        e.setStatut(dto.statut());
        e.setVolumeHoraireMax(dto.volumeHoraireMax());
        e.setDiplome(dto.diplome() == null || dto.diplome().isBlank() ? null : dto.diplome().trim());
        e.setSexe(dto.sexe());
        if (dto.typePersonnel() != null) {
            e.setTypePersonnel(dto.typePersonnel());
        }
        return e;
    }

    private EnseignantDto toDto(Enseignant e) {
        // Un élève ou un parent n'a besoin que du nom, dans son emploi du temps.
        if (securityService.estEleveOuParent(SecurityContextHolder.getContext().getAuthentication())) {
            return new EnseignantDto(e.getId(), null, null, e.getNom(), e.getPrenom(), e.getSpecialite(), null, null, null, null, null, null, null, null);
        }
        return new EnseignantDto(e.getId(), e.getUtilisateur() != null ? e.getUtilisateur().getId() : null,
                e.getMatriculeEnseignant(), e.getNom(), e.getPrenom(), e.getSpecialite(), e.getTelephone(),
                e.getEmail(), e.getDateEmbauche(), e.getStatut(), e.getVolumeHoraireMax(), e.getDiplome(), e.getTypePersonnel(), e.getSexe());
    }
}
