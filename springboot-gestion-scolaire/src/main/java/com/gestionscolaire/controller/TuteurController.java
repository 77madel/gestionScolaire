package com.gestionscolaire.controller;

import com.gestionscolaire.dto.TuteurDto;
import com.gestionscolaire.model.Tuteur;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.TuteurRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.TuteurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tuteurs")
@RequiredArgsConstructor
public class TuteurController {

    private final TuteurService tuteurService;
    private final EleveRepository eleveRepository;
    private final TuteurRepository tuteurRepository;
    private final UtilisateurRepository utilisateurRepository;

    /** Enfant(s) du compte PARENT actuellement connecté - cf. COM-03. */
    @GetMapping("/moi")
    public List<TuteurDto> moi() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        Utilisateur utilisateur = utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new com.gestionscolaire.exception.ResourceNotFoundException("Utilisateur introuvable."));
        return tuteurRepository.findByUtilisateurId(utilisateur.getId()).stream().map(this::toDto).toList();
    }

    /** Liste globale des tuteurs, tous élèves confondus, avec recherche optionnelle (nom/prénom tuteur ou élève, matricule). */
    @GetMapping
    public Page<TuteurDto> rechercher(@RequestParam(required = false) String q,
                                       @PageableDefault(size = 20) Pageable pageable) {
        return tuteurService.rechercher(q, pageable).map(this::toDto);
    }

    @GetMapping("/eleve/{eleveId}")
    public List<TuteurDto> findByEleve(@PathVariable UUID eleveId) {
        return tuteurService.findByEleve(eleveId).stream().map(this::toDto).toList();
    }

    @GetMapping("/eleve/{eleveId}/principal")
    public TuteurDto findContactPrincipal(@PathVariable UUID eleveId) {
        return toDto(tuteurService.findContactPrincipal(eleveId));
    }

    @PostMapping
    public ResponseEntity<TuteurDto> create(@Valid @RequestBody TuteurDto dto) {
        Tuteur cree = tuteurService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public TuteurDto update(@PathVariable UUID id, @Valid @RequestBody TuteurDto dto) {
        return toDto(tuteurService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        tuteurService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Tuteur toEntity(TuteurDto dto) {
        Tuteur t = new Tuteur();
        t.setId(dto.id());
        t.setEleve(eleveRepository.findById(dto.eleveId())
                .orElseThrow(() -> new com.gestionscolaire.exception.ResourceNotFoundException("Élève", dto.eleveId())));
        t.setNom(dto.nom());
        t.setPrenom(dto.prenom());
        t.setLienParente(dto.lienParente());
        t.setTelephone(dto.telephone());
        t.setEmail(dto.email());
        t.setAdresse(dto.adresse());
        t.setTuteurPrincipal(dto.tuteurPrincipal() != null ? dto.tuteurPrincipal() : Boolean.FALSE);
        return t;
    }

    private TuteurDto toDto(Tuteur t) {
        return new TuteurDto(t.getId(), t.getEleve().getId(), t.getNom(), t.getPrenom(), t.getLienParente(),
                t.getTelephone(), t.getEmail(), t.getAdresse(), t.getTuteurPrincipal(),
                t.getEleve().getPrenom() + " " + t.getEleve().getNom(), t.getEleve().getMatricule(),
                t.getUtilisateur() != null ? t.getUtilisateur().getId() : null);
    }
}
