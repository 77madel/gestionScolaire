package com.gestionscolaire.controller;

import com.gestionscolaire.dto.ChapitreDto;
import com.gestionscolaire.dto.CoursDetailDto;
import com.gestionscolaire.dto.CoursListeDto;
import com.gestionscolaire.dto.SupportDto;
import com.gestionscolaire.model.Chapitre;
import com.gestionscolaire.model.Cours;
import com.gestionscolaire.model.Support;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.TypeSupport;
import com.gestionscolaire.repository.ChapitreRepository;
import com.gestionscolaire.repository.SupportRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.CoursService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Espace élève "Mes cours" : cours de la classe de l'élève connecté (inscription VALIDE, année
 * active), avec le détail complet d'un cours sous forme d'arborescence de chapitres.
 */
@RestController
@RequestMapping("/api/espace-eleve/cours")
@RequiredArgsConstructor
public class EspaceEleveCoursController {

    private final CoursService coursService;
    private final UtilisateurRepository utilisateurRepository;
    private final ChapitreRepository chapitreRepository;
    private final SupportRepository supportRepository;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ELEVE')")
    public Page<CoursListeDto> findMesCours(@RequestParam(required = false) String q,
                                             @PageableDefault(size = 20) Pageable pageable) {
        Utilisateur utilisateur = utilisateurConnecte();
        return coursService.findPourEleveConnecte(utilisateur.getId(), q, pageable).map(this::toListeDto);
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ELEVE')")
    public CoursDetailDto findDetail(@PathVariable UUID id) {
        Utilisateur utilisateur = utilisateurConnecte();
        Cours cours = coursService.findDetailPourEleveConnecte(id, utilisateur.getId());
        return toDetailDto(cours);
    }

    private Utilisateur utilisateurConnecte() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return utilisateurRepository.findByLogin(authentication.getName())
                .orElseThrow(() -> new com.gestionscolaire.exception.ResourceNotFoundException("Utilisateur introuvable."));
    }

    private CoursListeDto toListeDto(Cours c) {
        long nbChapitres = chapitreRepository.findByCoursIdOrderByOrdre(c.getId()).size();
        long nbSupports = supportRepository.findByChapitre_CoursIdOrderByOrdre(c.getId()).size();
        return new CoursListeDto(c.getId(), c.getTitre(), c.getDescription(), c.getMatiere().getLibelle(),
                c.getMatiere().getCode(), c.getEnseignant().getPrenom() + " " + c.getEnseignant().getNom(), null,
                (int) nbChapitres, (int) nbSupports, c.getDateCreation());
    }

    private CoursDetailDto toDetailDto(Cours c) {
        List<Chapitre> chapitresPlats = chapitreRepository.findByCoursIdOrderByOrdre(c.getId());
        List<Support> supportsPlats = supportRepository.findByChapitre_CoursIdOrderByOrdre(c.getId());

        Map<UUID, List<Support>> supportsParChapitre = new HashMap<>();
        for (Support s : supportsPlats) {
            supportsParChapitre.computeIfAbsent(s.getChapitre().getId(), k -> new ArrayList<>()).add(s);
        }
        Map<UUID, List<Chapitre>> enfantsParParent = new HashMap<>();
        for (Chapitre ch : chapitresPlats) {
            UUID parentId = ch.getChapitreParent() != null ? ch.getChapitreParent().getId() : null;
            enfantsParParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(ch);
        }

        List<ChapitreDto> racines = construireChapitres(null, enfantsParParent, supportsParChapitre);

        return new CoursDetailDto(c.getId(), c.getTitre(), c.getDescription(), c.getMatiere().getLibelle(),
                c.getMatiere().getCode(), c.getClasse().getNom(),
                c.getEnseignant().getPrenom() + " " + c.getEnseignant().getNom(), null, c.getDateCreation(),
                chapitresPlats.size(), supportsPlats.size(), racines);
    }

    private List<ChapitreDto> construireChapitres(UUID parentId, Map<UUID, List<Chapitre>> enfantsParParent,
                                                    Map<UUID, List<Support>> supportsParChapitre) {
        List<Chapitre> enfants = enfantsParParent.getOrDefault(parentId, List.of());
        return enfants.stream().map(ch -> {
            List<Support> supports = supportsParChapitre.getOrDefault(ch.getId(), List.of());
            List<SupportDto> supportsDto = supports.stream().map(this::toSupportDto).toList();
            List<ChapitreDto> sousChapitres = construireChapitres(ch.getId(), enfantsParParent, supportsParChapitre);
            return new ChapitreDto(ch.getId(), ch.getTitre(), ch.getOrdre(), supportsDto.size(), sousChapitres, supportsDto);
        }).toList();
    }

    private SupportDto toSupportDto(Support s) {
        String urlExterne = s.getType() == TypeSupport.LIEN ? s.getUrlOuFichier() : null;
        return new SupportDto(s.getId(), s.getTitre(), s.getType(), s.getNomFichierOriginal(), urlExterne,
                s.getOrdre(), s.getDateAjout());
    }
}
