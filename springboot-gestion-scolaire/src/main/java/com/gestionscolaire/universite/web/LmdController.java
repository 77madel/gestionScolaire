package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.Ecue;
import com.gestionscolaire.universite.model.ParametresLmd;
import com.gestionscolaire.universite.model.Parcours;
import com.gestionscolaire.universite.model.Semestre;
import com.gestionscolaire.universite.model.SessionExamen;
import com.gestionscolaire.universite.model.UniteEnseignement;
import com.gestionscolaire.universite.service.LmdService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Module université (système LMD). Toutes les routes répondent 404 hors d'un établissement universitaire.
 * Transactionnel : open-in-view est désactivé et les réponses parcourent l'offre (semestre -> UE ->
 * ECUE, groupes du parcours), chargée à la demande dans la même transaction que le service.
 */
@RestController
@Transactional
@RequestMapping("/api/lmd")
@RequiredArgsConstructor
@ModuleRequis(Module.LMD)
public class LmdController {

    private final LmdService lmdService;

    @GetMapping("/parametres")
    public LmdDto.Parametres parametres() {
        return versDto(lmdService.parametres());
    }

    @PutMapping("/parametres")
    public LmdDto.Parametres enregistrerParametres(@Valid @RequestBody LmdDto.Parametres dto) {
        return versDto(lmdService.enregistrerParametres(dto));
    }

    @GetMapping("/parcours")
    public List<LmdDto.Parcours> parcours() {
        return lmdService.parcours().stream().map(LmdController::versDto).toList();
    }

    @PostMapping("/parcours")
    @ResponseStatus(HttpStatus.CREATED)
    public LmdDto.Parcours creerParcours(@Valid @RequestBody LmdDto.SaisieParcours dto) {
        return versDto(lmdService.creerParcours(dto));
    }

    @PutMapping("/parcours/{id}")
    public LmdDto.Parcours modifierParcours(@PathVariable UUID id, @Valid @RequestBody LmdDto.SaisieParcours dto) {
        return versDto(lmdService.modifierParcours(id, dto));
    }

    @DeleteMapping("/parcours/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerParcours(@PathVariable UUID id) {
        lmdService.supprimerParcours(id);
    }

    /** Offre complète d'un parcours : semestres, UE (crédits) et ECUE (coefficients). */
    @GetMapping("/parcours/{id}/semestres")
    public List<LmdDto.Semestre> semestres(@PathVariable UUID id) {
        return lmdService.semestres(id).stream().map(this::versDto).toList();
    }

    @PostMapping("/semestres")
    @ResponseStatus(HttpStatus.CREATED)
    public LmdDto.Semestre creerSemestre(@Valid @RequestBody LmdDto.SaisieSemestre dto) {
        return versDto(lmdService.creerSemestre(dto));
    }

    @DeleteMapping("/semestres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerSemestre(@PathVariable UUID id) {
        lmdService.supprimerSemestre(id);
    }

    @PostMapping("/ue")
    @ResponseStatus(HttpStatus.CREATED)
    public LmdDto.Ue creerUe(@Valid @RequestBody LmdDto.SaisieUe dto) {
        return versDto(lmdService.creerUe(dto));
    }

    @DeleteMapping("/ue/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerUe(@PathVariable UUID id) {
        lmdService.supprimerUe(id);
    }

    @PostMapping("/ecue")
    @ResponseStatus(HttpStatus.CREATED)
    public LmdDto.Ecue creerEcue(@Valid @RequestBody LmdDto.SaisieEcue dto) {
        return versDto(lmdService.creerEcue(dto));
    }

    @DeleteMapping("/ecue/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerEcue(@PathVariable UUID id) {
        lmdService.supprimerEcue(id);
    }

    @GetMapping("/ecue/{id}/notes")
    public List<LmdDto.LigneNote> grille(@PathVariable UUID id, @RequestParam UUID anneeScolaireId,
                                         @RequestParam SessionExamen session) {
        return lmdService.grille(id, anneeScolaireId, session);
    }

    @PutMapping("/notes")
    public LmdDto.LigneNote saisirNote(@Valid @RequestBody LmdDto.SaisieNote dto) {
        var note = lmdService.saisirNote(dto);
        var e = note.getEleve();
        return new LmdDto.LigneNote(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), null, note.getValeur(), true);
    }

    @GetMapping("/semestres/{id}/resultats")
    public List<LmdDto.ResultatEtudiant> resultats(@PathVariable UUID id, @RequestParam UUID anneeScolaireId) {
        return lmdService.resultats(id, anneeScolaireId);
    }

    @GetMapping("/semestres/{id}/releve")
    public LmdDto.Releve releve(@PathVariable UUID id, @RequestParam UUID anneeScolaireId, @RequestParam UUID eleveId) {
        return lmdService.releve(id, anneeScolaireId, eleveId);
    }

    @GetMapping("/progression")
    public List<LmdDto.Progression> progression(@RequestParam UUID parcoursId, @RequestParam UUID niveauId,
                                                @RequestParam UUID anneeScolaireId) {
        return lmdService.progression(parcoursId, niveauId, anneeScolaireId);
    }

    private static LmdDto.Parametres versDto(ParametresLmd p) {
        return new LmdDto.Parametres(p.getSeuilValidation(), p.getCompensation(), p.getRegleRattrapage(), p.getDetteCreditsMax());
    }

    private static LmdDto.Parcours versDto(Parcours p) {
        return new LmdDto.Parcours(p.getId(), p.getDomaine(), p.getMention(), p.getLibelle(),
                p.getGroupes().stream().map(c -> new LmdDto.Groupe(c.getId(), c.getNom(), c.getNiveau().getId()))
                        .sorted(Comparator.comparing(LmdDto.Groupe::nom)).toList());
    }

    private LmdDto.Semestre versDto(Semestre s) {
        List<LmdDto.Ue> ues = lmdService.ues(s.getId()).stream().map(this::versDto).toList();
        return new LmdDto.Semestre(s.getId(), s.getNumero(), s.code(), s.getNiveau().getId(), s.getNiveau().getLibelle(),
                ues.stream().mapToInt(LmdDto.Ue::credits).sum(), ues);
    }

    private LmdDto.Ue versDto(UniteEnseignement ue) {
        return new LmdDto.Ue(ue.getId(), ue.getCode(), ue.getLibelle(), ue.getCredits(),
                lmdService.ecues(ue.getId()).stream().map(LmdController::versDto).toList());
    }

    private static LmdDto.Ecue versDto(Ecue e) {
        return new LmdDto.Ecue(e.getId(), e.getLibelle(), e.getCoefficient());
    }
}
