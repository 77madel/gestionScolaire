package com.gestionscolaire.controller;

import com.gestionscolaire.dto.CreneauEdtDto;
import com.gestionscolaire.dto.EdtDtos.ModificationDto;
import com.gestionscolaire.edt.EmploiDuTempsService;
import com.gestionscolaire.edt.RemplacementService;
import com.gestionscolaire.model.CreneauEdt;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** Lecture de l'emploi du temps qui s'applique, par classe, enseignant ou salle (EDT-07). Pour le composer : EmploiDuTempsController. */
@RestController
@RequestMapping("/api/creneaux-edt")
@RequiredArgsConstructor
public class CreneauEdtController {

    private final EmploiDuTempsService emplois;
    private final RemplacementService remplacements;

    @GetMapping("/classe/{classeId}")
    public List<CreneauEdtDto> classe(@PathVariable UUID classeId, @RequestParam UUID anneeScolaireId) {
        return lire(anneeScolaireId, c -> c.getClasse().getId().equals(classeId));
    }

    @GetMapping("/enseignant/{enseignantId}")
    public List<CreneauEdtDto> enseignant(@PathVariable UUID enseignantId, @RequestParam UUID anneeScolaireId) {
        return lire(anneeScolaireId, c -> c.getEnseignant().getId().equals(enseignantId));
    }

    @GetMapping("/salle/{salleId}")
    public List<CreneauEdtDto> salle(@PathVariable UUID salleId, @RequestParam UUID anneeScolaireId) {
        return lire(anneeScolaireId, c -> c.getSalle().getId().equals(salleId));
    }

    /** Ses cours d'aujourd'hui, pour faire l'appel : ceux qu'il remplace en plus, ceux qu'un autre fait en moins (ABS-01). */
    @GetMapping("/enseignant/{enseignantId}/aujourdhui")
    public List<CreneauEdtDto> aujourdhui(@PathVariable UUID enseignantId, @RequestParam UUID anneeScolaireId) {
        return remplacements.duJour(enseignantId, LocalDate.now()).stream().filter(o -> o.creneau().getAnneeScolaire().getId().equals(anneeScolaireId))
                .map(o -> new CreneauEdtDto(o.creneau().getId(), o.creneau().getClasse().getId(), o.creneau().getMatiere().getId(), o.enseignant().getId(), o.salle().getId(), anneeScolaireId,
                        o.heure().jour(), o.heure().debut(), o.heure().fin())).toList();
    }

    @GetMapping("/classe/{classeId}/changements")
    public List<ModificationDto> changementsClasse(@PathVariable UUID classeId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return remplacements.pourLaClasse(classeId, debut, fin);
    }

    @GetMapping("/enseignant/{enseignantId}/changements")
    public List<ModificationDto> changementsEnseignant(@PathVariable UUID enseignantId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return remplacements.pourLEnseignant(enseignantId, debut, fin);
    }

    private List<CreneauEdtDto> lire(UUID anneeId, Predicate<CreneauEdt> choix) {
        return emplois.enVigueur(anneeId).stream().filter(choix).map(c -> new CreneauEdtDto(c.getId(), c.getClasse().getId(), c.getMatiere().getId(), c.getEnseignant().getId(), c.getSalle().getId(), anneeId,
                c.getJourSemaine(), c.getHeureDebut(), c.getHeureFin())).toList();
    }
}
