package com.gestionscolaire.personnel;

import com.gestionscolaire.dto.PersonnelDtos.*;
import com.gestionscolaire.service.EnseignantConnecte;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** L'enseignant voit ses contrats et ses heures, et déclare ses absences. */
@RestController
@RequestMapping("/api/mon-dossier")
@RequiredArgsConstructor
public class MonDossierController {

    private final ContratsPersonnel contrats;
    private final HeuresPersonnel heures;
    private final AbsencesPersonnel absences;
    private final EnseignantConnecte moi;

    @GetMapping
    public DossierPersonnelDto dossier() {
        return contrats.dossier(moi.id());
    }

    @GetMapping("/papiers/{id}")
    public ResponseEntity<byte[]> papier(@PathVariable UUID id) {
        return PersonnelController.envoyer(contrats.papier(id, moi.id()));
    }

    @GetMapping("/heures")
    public DetailHeuresDto heures(@RequestParam String mois) {
        return heures.detail(moi.id(), mois);
    }

    @PostMapping("/heures/{id}/contester")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void contester(@PathVariable UUID id, @Valid @RequestBody ContestationDto dto) {
        heures.contester(id, moi.id(), dto.motif());
    }

    @GetMapping("/absences")
    public List<AbsencePersonnelDto> absences() {
        return absences.de(moi.id());
    }

    @PostMapping("/absences")
    @ResponseStatus(HttpStatus.CREATED)
    public void declarer(@Valid @RequestBody AbsencePersonnelSaisieDto dto) {
        absences.declarer(moi.id(), dto);
    }

    @DeleteMapping("/absences/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(@PathVariable UUID id) {
        absences.supprimer(id, moi.id());
    }
}
