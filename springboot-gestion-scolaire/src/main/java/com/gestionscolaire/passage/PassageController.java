package com.gestionscolaire.passage;

import com.gestionscolaire.dto.PassageDtos.*;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.DecisionFinAnneeService;
import com.gestionscolaire.service.DecisionFinAnneeService.Propositions;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Conseil de fin d'année, orientation, préparation de la rentrée et anciens élèves. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PassageController {

    private final ConseilDeClasse conseil;
    private final CampagnePassage campagne;
    private final DecisionFinAnneeService decisions;
    private final OrientationService orientation;
    private final RentreeService rentree;
    private final AnciensEleves anciens;
    private final AuteurCourant auteur;

    // --- Conseil ---

    @GetMapping("/decisions-fin-annee/classes")
    public List<ClasseDecisionsDto> classes(@RequestParam UUID anneeScolaireId) {
        return conseil.classes(anneeScolaireId);
    }

    @GetMapping("/decisions-fin-annee/classes/{classeId}")
    public List<DecisionLigneDto> classe(@PathVariable UUID classeId) {
        return conseil.classe(classeId);
    }

    /** Propose pour toute la classe ; refus : ceux pour qui il manque une note ou un résultat. */
    @PostMapping("/decisions-fin-annee/proposer-masse")
    public BilanDto proposer(@RequestParam UUID classeId, @RequestParam UUID anneeScolaireId) {
        Propositions p = decisions.proposerPourClasse(classeId, anneeScolaireId);
        return new BilanDto(p.faites().size(), p.refus().stream().map(r -> new RefusDto(CampagnePassage.nom(r.eleve()), r.raison())).toList());
    }

    @PostMapping("/decisions-fin-annee/valider-lot")
    public BilanDto validerLot(@Valid @RequestBody LotDecisionsDto dto) {
        return campagne.valider(dto, auteur.id());
    }

    @PostMapping("/decisions-fin-annee/{id}/rouvrir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rouvrir(@PathVariable UUID id) {
        decisions.rouvrir(id);
        auteur.tracer("DECISION_ROUVERTE", "DecisionFinAnnee", id, null, null);
    }

    @GetMapping("/decisions-fin-annee/reglages")
    public ReglagePassageDto reglages() {
        return conseil.reglages();
    }

    @PutMapping("/decisions-fin-annee/reglages")
    public ReglagePassageDto regler(@Valid @RequestBody ReglagePassageDto dto) {
        return conseil.regler(dto);
    }

    // --- Orientation ---

    @GetMapping("/orientation/classes")
    public List<ClasseChoixDto> classesOrientation(@RequestParam UUID anneeScolaireId) {
        return orientation.classes(anneeScolaireId);
    }

    @GetMapping("/orientation/classes/{classeId}")
    public ClasseOrientationDto orientation(@PathVariable UUID classeId) {
        return orientation.classe(classeId);
    }

    @PutMapping("/orientation/inscriptions/{inscriptionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void voeux(@PathVariable UUID inscriptionId, @Valid @RequestBody VoeuxSaisieDto dto) {
        orientation.ecrire(inscriptionId, dto);
    }

    /** Vide si l'élève n'a rien à choisir. */
    @GetMapping("/espace-eleve/orientation/{eleveId}")
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public List<VoeuxFamilleDto> voeuxFamille(@PathVariable UUID eleveId) {
        VoeuxFamilleDto voeux = orientation.famille(eleveId);
        return voeux == null ? List.of() : List.of(voeux);
    }

    @PutMapping("/espace-eleve/orientation/{eleveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public void ecrireVoeuxFamille(@PathVariable UUID eleveId, @Valid @RequestBody VoeuxSaisieDto dto) {
        orientation.ecrireFamille(eleveId, dto);
    }

    // --- Rentrée : la direction ---

    @GetMapping("/annees-scolaires/{id}/rentree")
    public RentreeDto rentree(@PathVariable UUID id) {
        return rentree.lire(id);
    }

    @PostMapping("/annees-scolaires/{id}/rentree/preparer")
    public BilanDto preparer(@PathVariable UUID id) {
        return rentree.preparer(id);
    }

    @PostMapping("/annees-scolaires/{id}/rentree/annoncer")
    public AnnonceRentreeDto annoncer(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean confirme) {
        return rentree.annoncer(id, confirme);
    }

    // --- Anciens élèves ---

    @GetMapping("/anciens-eleves")
    public Page<AncienDto> anciens(@RequestParam(defaultValue = "") String q, @PageableDefault(size = 20) Pageable page) {
        return anciens.chercher(q, page);
    }

    @GetMapping("/anciens-eleves/situations")
    public SituationsDto situations() {
        return anciens.situations();
    }

    @PutMapping("/anciens-eleves/{eleveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suivre(@PathVariable UUID eleveId, @Valid @RequestBody SuiviSaisieDto dto) {
        anciens.ecrire(eleveId, dto);
    }

    @DeleteMapping("/anciens-eleves/{eleveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void neplusSuivre(@PathVariable UUID eleveId) {
        anciens.effacer(eleveId);
    }
}
