package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.AnneeUniversitaireService;
import com.gestionscolaire.universite.service.GroupeService;
import com.gestionscolaire.universite.web.ScolariteDto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Années académiques, calendriers, frais d'inscription et groupes. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class AnneeUniversitaireController {

    private final AnneeUniversitaireService anneeService;
    private final GroupeService groupeService;

    @GetMapping("/annees")
    public List<AnneeDto> annees() {
        return anneeService.lister();
    }

    @GetMapping("/annees/{id}")
    public AnneeDetailDto annee(@PathVariable UUID id) {
        return anneeService.detail(id);
    }

    @PostMapping("/annees")
    @ResponseStatus(HttpStatus.CREATED)
    public AnneeDetailDto creerAnnee(@Valid @RequestBody AnneeSaisieDto dto) {
        return anneeService.creer(dto);
    }

    @PutMapping("/annees/{id}")
    public AnneeDetailDto modifierAnnee(@PathVariable UUID id, @Valid @RequestBody AnneeSaisieDto dto) {
        return anneeService.modifier(id, dto);
    }

    @DeleteMapping("/annees/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerAnnee(@PathVariable UUID id) {
        anneeService.supprimer(id);
    }

    @PostMapping("/annees/{id}/ouvrir")
    public AnneeDetailDto ouvrir(@PathVariable UUID id) {
        return anneeService.ouvrir(id);
    }

    @PostMapping("/annees/{id}/cloturer")
    public AnneeDetailDto cloturer(@PathVariable UUID id) {
        return anneeService.cloturer(id);
    }

    @PostMapping("/annees/{id}/courante")
    public AnneeDetailDto definirCourante(@PathVariable UUID id) {
        return anneeService.definirCourante(id);
    }

    @PostMapping("/annees/{id}/reconduire")
    public AnneeDetailDto reconduire(@PathVariable UUID id, @Valid @RequestBody RepriseDto dto) {
        return anneeService.reconduire(id, dto.anneeSourceId());
    }

    /** formation absente : calendrier commun. */
    @PutMapping("/annees/{id}/calendrier")
    public AnneeDetailDto enregistrerCalendrier(@PathVariable UUID id, @RequestParam(required = false) UUID formation,
                                                @Valid @RequestBody CalendrierSaisieDto dto) {
        return anneeService.enregistrerCalendrier(id, formation, dto.periodes());
    }

    @DeleteMapping("/annees/{id}/calendrier")
    public AnneeDetailDto supprimerCalendrier(@PathVariable UUID id, @RequestParam UUID formation) {
        return anneeService.supprimerCalendrier(id, formation);
    }

    @GetMapping("/annees/{id}/tarifs")
    public List<TarifDto> tarifs(@PathVariable UUID id) {
        return anneeService.tarifs(id);
    }

    @PutMapping("/annees/{id}/tarifs")
    public TarifDto enregistrerTarif(@PathVariable UUID id, @Valid @RequestBody TarifDto dto) {
        return anneeService.enregistrerTarif(id, dto);
    }

    // --- Groupes ---

    @GetMapping("/groupes")
    public List<GroupeDto> groupes(@RequestParam UUID annee) {
        return groupeService.lister(annee);
    }

    @GetMapping("/groupes/{id}")
    public GroupeDetailDto groupe(@PathVariable UUID id) {
        return groupeService.detail(id);
    }

    @PostMapping("/groupes")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupeDto creerGroupe(@Valid @RequestBody GroupeSaisieDto dto) {
        return groupeService.creer(dto);
    }

    @PutMapping("/groupes/{id}")
    public GroupeDto modifierGroupe(@PathVariable UUID id, @Valid @RequestBody GroupeModificationDto dto) {
        return groupeService.modifier(id, dto);
    }

    @DeleteMapping("/groupes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerGroupe(@PathVariable UUID id) {
        groupeService.supprimer(id);
    }

    @PostMapping("/groupes/repartir")
    public RepartitionResultatDto repartir(@Valid @RequestBody RepartitionDto dto) {
        return groupeService.repartir(dto);
    }

    @PostMapping("/groupes/{id}/membres")
    public GroupeDetailDto affecter(@PathVariable UUID id, @Valid @RequestBody AffectationDto dto) {
        return groupeService.affecter(id, dto);
    }

    @DeleteMapping("/groupes/{id}/membres/{inscriptionId}")
    public GroupeDetailDto retirer(@PathVariable UUID id, @PathVariable UUID inscriptionId) {
        return groupeService.retirer(id, inscriptionId);
    }
}
