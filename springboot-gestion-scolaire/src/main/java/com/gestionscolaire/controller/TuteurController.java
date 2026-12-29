package com.gestionscolaire.controller;

import com.gestionscolaire.dto.ParentConnuDto;
import com.gestionscolaire.dto.TuteurDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.TuteurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tuteurs")
@RequiredArgsConstructor
public class TuteurController {

    private final TuteurService tuteurService;
    private final UtilisateurRepository utilisateurRepository;

    /** Enfant(s) du compte PARENT actuellement connecté - cf. COM-03. */
    @GetMapping("/moi")
    public List<TuteurDto> moi() {
        Utilisateur utilisateur = utilisateurRepository.findByLogin(SecurityContextHolder.getContext().getAuthentication().getName())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable."));
        return tuteurService.findByCompte(utilisateur.getId());
    }

    /** Liste globale des tuteurs, tous élèves confondus, avec recherche optionnelle (nom/prénom tuteur ou élève, matricule). */
    @GetMapping
    public Page<TuteurDto> rechercher(@RequestParam(required = false) String q, @PageableDefault(size = 20) Pageable pageable) {
        return tuteurService.rechercher(q, pageable);
    }

    /** Parents déjà enregistrés, pour relier un autre enfant de la famille. */
    @GetMapping("/connus")
    @PreAuthorize("hasAnyRole('ADMINISTRATEUR','SECRETARIAT')")
    public List<ParentConnuDto> parentsConnus(@RequestParam String q) {
        return tuteurService.parentsConnus(q);
    }

    @GetMapping("/eleve/{eleveId}")
    public List<TuteurDto> findByEleve(@PathVariable UUID eleveId) {
        return tuteurService.findByEleve(eleveId);
    }

    @GetMapping("/eleve/{eleveId}/principal")
    public TuteurDto findContactPrincipal(@PathVariable UUID eleveId) {
        return tuteurService.findContactPrincipal(eleveId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TuteurDto create(@Valid @RequestBody TuteurDto dto) {
        return tuteurService.create(dto);
    }

    @PutMapping("/{id}")
    public TuteurDto update(@PathVariable UUID id, @Valid @RequestBody TuteurDto dto) {
        return tuteurService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        tuteurService.deleteById(id);
    }
}
