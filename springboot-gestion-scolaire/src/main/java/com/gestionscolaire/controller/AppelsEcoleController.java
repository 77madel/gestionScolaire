package com.gestionscolaire.controller;

import com.gestionscolaire.absences.*;
import com.gestionscolaire.dto.AbsencesDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Appel, suivi des absences par la surveillance, et jours sans cours. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AppelsEcoleController {

    private final AppelsEcoleService appels;
    private final SuiviAbsencesService suivi;
    private final MessagesAbsenceService messages;
    private final ReglageAbsenceService reglages;
    private final JoursNonTravaillesService calendrier;

    @GetMapping("/appels")
    public AppelsDto lire(@RequestParam LocalDate du, @RequestParam(defaultValue = "1") int jours, @RequestParam(required = false) UUID enseignantId, @RequestParam(required = false) UUID classeId) {
        return appels.lire(du, jours, enseignantId, classeId);
    }

    @PutMapping("/appels")
    public ResultatAppelDto enregistrer(@Valid @RequestBody AppelSaisiDto dto) {
        return appels.enregistrer(dto);
    }

    @GetMapping(value = "/appels/feuille.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] feuille(@RequestParam UUID classeId, @RequestParam LocalDate du) {
        return appels.feuille(classeId, du);
    }

    @GetMapping("/suivi-absences/journee")
    public JourneeDto journee(@RequestParam LocalDate date) {
        return suivi.journee(date);
    }

    @GetMapping("/suivi-absences/a-traiter")
    public ATraiterDto aTraiter() {
        return suivi.aTraiter();
    }

    @PostMapping("/suivi-absences/justificatifs/{absenceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decider(@PathVariable UUID absenceId, @Valid @RequestBody DecisionJustificatifDto dto) {
        suivi.decider(absenceId, dto);
    }

    @PostMapping("/suivi-absences/messages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deciderMessages(@Valid @RequestBody DecisionMessagesDto dto) {
        messages.decider(dto.ids(), dto.envoyer());
    }

    @GetMapping("/reglage-absences")
    public ReglageAbsenceDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/reglage-absences")
    public ReglageAbsenceDto regler(@Valid @RequestBody ReglageAbsenceDto dto) {
        return reglages.enregistrer(dto);
    }

    @GetMapping("/jours-non-travailles")
    public List<JourNonTravailleDto> jours(@RequestParam UUID anneeId) {
        return calendrier.lister(anneeId);
    }

    @PostMapping("/jours-non-travailles")
    public List<JourNonTravailleDto> ajouterJour(@RequestParam UUID anneeId, @Valid @RequestBody JourNonTravailleDto dto) {
        return calendrier.ajouter(anneeId, dto);
    }

    @PostMapping("/jours-non-travailles/fetes")
    public List<JourNonTravailleDto> ajouterLesFetes(@RequestParam UUID anneeId) {
        return calendrier.ajouterLesFetes(anneeId);
    }

    @PutMapping("/jours-non-travailles/{id}")
    public List<JourNonTravailleDto> modifierJour(@PathVariable UUID id, @Valid @RequestBody JourNonTravailleDto dto) {
        return calendrier.modifier(id, dto);
    }

    @DeleteMapping("/jours-non-travailles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerJour(@PathVariable UUID id) {
        calendrier.supprimer(id);
    }
}
