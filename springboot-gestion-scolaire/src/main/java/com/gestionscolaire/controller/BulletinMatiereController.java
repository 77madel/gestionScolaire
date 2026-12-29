package com.gestionscolaire.controller;

import com.gestionscolaire.dto.AppreciationDto;
import com.gestionscolaire.dto.BulletinMatiereDto;
import com.gestionscolaire.model.BulletinMatiere;
import com.gestionscolaire.service.BulletinMatiereService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Les lignes (moyenne, coefficient) sont créées automatiquement par BulletinService.genererBulletin.
 * Seule l'appréciation de matière peut être saisie après coup, par l'enseignant affecté à cette
 * classe/matière - cf. NOT-04.
 */
@RestController
@RequestMapping("/api/bulletin-matiere")
@RequiredArgsConstructor
public class BulletinMatiereController {

    private final BulletinMatiereService bulletinMatiereService;

    @GetMapping("/{id}")
    public BulletinMatiereDto findById(@PathVariable UUID id) {
        return toDto(bulletinMatiereService.findById(id));
    }

    @GetMapping("/bulletin/{bulletinId}")
    public List<BulletinMatiereDto> findByBulletin(@PathVariable UUID bulletinId) {
        return bulletinMatiereService.findByBulletin(bulletinId).stream().map(this::toDto).toList();
    }

    @PutMapping("/{id}/appreciation")
    public BulletinMatiereDto saisirAppreciation(@PathVariable UUID id, @RequestBody AppreciationDto dto) {
        return toDto(bulletinMatiereService.saisirAppreciation(id, dto.appreciation()));
    }

    private BulletinMatiereDto toDto(BulletinMatiere bm) {
        return new BulletinMatiereDto(bm.getId(), bm.getBulletin().getId(), bm.getMatiere().getId(),
                com.gestionscolaire.regles.Moyennes.affichee(bm.getMoyenneMatiere()), bm.getCoefficient(), bm.getAppreciationMatiere(), bm.getNotesDetail());
    }
}
