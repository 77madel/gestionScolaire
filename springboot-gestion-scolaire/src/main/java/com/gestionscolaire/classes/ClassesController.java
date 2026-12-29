package com.gestionscolaire.classes;

import com.gestionscolaire.dto.ClassesDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Vie des classes dans l'année : effectifs, changements, répartition, affectations groupées, copie d'une année. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ClassesController {

    private final EffectifsService effectifs;
    private final ChangementClasseService changements;
    private final RepartitionService repartition;
    private final AffectationsService affectations;
    private final CopieAnneeService copies;

    @GetMapping("/classes/effectifs")
    public List<EffectifDto> effectifs(@RequestParam UUID anneeScolaireId) {
        return effectifs.effectifs(anneeScolaireId);
    }

    @PostMapping("/classes/{id}/dedoubler")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, UUID> dedoubler(@PathVariable UUID id, @Valid @RequestBody DedoublementDto dto) {
        return Map.of("id", effectifs.dedoubler(id, dto));
    }

    @PostMapping("/inscriptions/{id}/transferer")
    public List<ChangementDto> changer(@PathVariable UUID id, @Valid @RequestBody ChangementSaisieDto dto) {
        return changements.changer(id, dto);
    }

    @GetMapping("/inscriptions/eleve/{eleveId}/changements-classe")
    public List<ChangementDto> historique(@PathVariable UUID eleveId) {
        return changements.historique(eleveId);
    }

    @GetMapping("/repartition-classes")
    public RepartitionDto proposer(@RequestParam UUID anneeScolaireId, @RequestParam UUID niveauId, @RequestParam(required = false) UUID filiereId, @RequestParam(defaultValue = "MINIMUM") Etendue etendue,
                                   @RequestParam(defaultValue = "INDIFFERENT") Fratries fratries) {
        return repartition.proposer(anneeScolaireId, niveauId, filiereId, etendue, fratries);
    }

    @PostMapping("/repartition-classes")
    public Map<String, Integer> appliquer(@Valid @RequestBody MouvementsDto dto) {
        return Map.of("changements", repartition.appliquer(dto));
    }

    @PostMapping("/affectations-enseignants/maitre-unique")
    public MaitreUniqueResultatDto confierLaClasse(@Valid @RequestBody MaitreUniqueDto dto) {
        return affectations.confierLaClasse(dto);
    }

    @PostMapping("/affectations-enseignants/reunir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reunir(@Valid @RequestBody RegroupementDto dto) {
        affectations.reunir(dto.affectationIds());
    }

    @PostMapping("/affectations-enseignants/{id}/separer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void separer(@PathVariable UUID id) {
        affectations.separer(id);
    }

    @PostMapping("/affectations-enseignants/{id}/remplacer")
    public ChangementEnseignantDto remplacer(@PathVariable UUID id, @Valid @RequestBody NouvelEnseignantDto dto) {
        return affectations.remplacer(id, dto.enseignantId());
    }

    @GetMapping("/annees-scolaires/{id}/structure")
    public StructureDto structure(@PathVariable UUID id) {
        return copies.structure(id);
    }

    @PostMapping("/annees-scolaires/{id}/copier-structure")
    public CopieResultatDto copier(@PathVariable UUID id, @Valid @RequestBody CopieDto dto) {
        return copies.copier(id, dto);
    }
}
