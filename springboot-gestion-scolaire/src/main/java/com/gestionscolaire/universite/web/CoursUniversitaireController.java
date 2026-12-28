package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.ContenuCoursService;
import com.gestionscolaire.universite.service.CoursUniversitaireService;
import com.gestionscolaire.universite.service.DevoirCoursService;
import com.gestionscolaire.universite.web.CoursDtos.CahierSaisieDto;
import com.gestionscolaire.universite.web.CoursDtos.CoursDto;
import com.gestionscolaire.universite.web.CoursDtos.DevoirDetailDto;
import com.gestionscolaire.universite.web.CoursDtos.DevoirSaisieDto;
import com.gestionscolaire.universite.web.CoursDtos.EspaceCoursDto;
import com.gestionscolaire.universite.web.CoursDtos.ReglageCoursDto;
import com.gestionscolaire.universite.web.CoursDtos.RetourDepotDto;
import com.gestionscolaire.universite.web.CoursDtos.SupportSaisieDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Cours côté enseignant ; le responsable et la direction les lisent (EF-CRS). */
@RestController
@RequestMapping("/api/universite/cours")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class CoursUniversitaireController {

    private final CoursUniversitaireService cours;
    private final ContenuCoursService contenus;
    private final DevoirCoursService devoirs;

    @GetMapping("/miens")
    public List<CoursDto> miens() {
        return cours.miens();
    }

    @GetMapping
    public List<CoursDto> semestre(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return cours.semestre(annee, formation, semestre);
    }

    @GetMapping("/{annee}/{ec}")
    public EspaceCoursDto un(@PathVariable UUID annee, @PathVariable UUID ec) {
        return cours.pourEnseignant(annee, ec);
    }

    // --- Documents ---

    @PostMapping("/{annee}/{ec}/supports")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceCoursDto ajouterSupport(@PathVariable UUID annee, @PathVariable UUID ec, @Valid @ModelAttribute SupportSaisieDto dto) {
        return contenus.ajouterSupport(annee, ec, dto);
    }

    @PostMapping("/supports/{id}")
    public EspaceCoursDto modifierSupport(@PathVariable UUID id, @Valid @ModelAttribute SupportSaisieDto dto) {
        return contenus.modifierSupport(id, dto);
    }

    @DeleteMapping("/supports/{id}")
    public EspaceCoursDto retirerSupport(@PathVariable UUID id) {
        return contenus.retirerSupport(id);
    }

    @GetMapping("/supports/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return PresenceController.reponse(contenus.fichier(id));
    }

    // --- Cahier de textes ---

    @PostMapping("/{annee}/{ec}/cahier")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceCoursDto ajouterAuCahier(@PathVariable UUID annee, @PathVariable UUID ec, @Valid @RequestBody CahierSaisieDto dto) {
        return contenus.ajouterAuCahier(annee, ec, dto);
    }

    @PutMapping("/cahier/{id}")
    public EspaceCoursDto modifierCahier(@PathVariable UUID id, @Valid @RequestBody CahierSaisieDto dto) {
        return contenus.modifierCahier(id, dto);
    }

    @DeleteMapping("/cahier/{id}")
    public EspaceCoursDto retirerDuCahier(@PathVariable UUID id) {
        return contenus.retirerDuCahier(id);
    }

    // --- Devoirs ---

    @PostMapping("/{annee}/{ec}/devoirs")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceCoursDto creerDevoir(@PathVariable UUID annee, @PathVariable UUID ec, @Valid @ModelAttribute DevoirSaisieDto dto) {
        return devoirs.creer(annee, ec, dto);
    }

    @GetMapping("/devoirs/{id}")
    public DevoirDetailDto devoir(@PathVariable UUID id) {
        return devoirs.detail(id);
    }

    @PostMapping("/devoirs/{id}")
    public DevoirDetailDto modifierDevoir(@PathVariable UUID id, @Valid @ModelAttribute DevoirSaisieDto dto) {
        return devoirs.modifier(id, dto);
    }

    @DeleteMapping("/devoirs/{id}")
    public EspaceCoursDto retirerDevoir(@PathVariable UUID id) {
        return devoirs.retirer(id);
    }

    @GetMapping("/devoirs/{id}/fichier")
    public ResponseEntity<byte[]> sujet(@PathVariable UUID id) {
        return PresenceController.reponse(devoirs.sujet(id, false));
    }

    @GetMapping("/depots/{id}/fichier")
    public ResponseEntity<byte[]> travail(@PathVariable UUID id) {
        return PresenceController.reponse(devoirs.travail(id));
    }

    @PostMapping("/depots/{id}/retour")
    public DevoirDetailDto repondre(@PathVariable UUID id, @Valid @RequestBody RetourDepotDto dto) {
        return devoirs.repondre(id, dto.retour());
    }

    // --- Réglages ---

    @GetMapping("/reglage")
    public ReglageCoursDto reglage() {
        return cours.reglage();
    }

    @PutMapping("/reglage")
    public ReglageCoursDto regler(@Valid @RequestBody ReglageCoursDto dto) {
        return cours.regler(dto);
    }
}
