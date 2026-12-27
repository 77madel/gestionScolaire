package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.universite.service.DroitsService;
import com.gestionscolaire.universite.web.DroitsDtos.*;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;
import com.gestionscolaire.universite.web.DroitsDtos.PerimetreDto;

/** Rôles et droits : la direction les règle, chacun lit les siens pour que l'écran ne montre que ce qui lui est ouvert (EF-SEC-05). */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class DroitsController {

    private final DroitsService droits;

    @GetMapping("/mes-droits")
    public Set<Droit> mesDroits() {
        return droits.mesDroits();
    }

    /** Unités et formations auxquelles le compte connecté est limité ; vide s'il voit toute l'université. */
    @GetMapping("/mon-perimetre")
    public List<String> monPerimetre() {
        return droits.monPerimetre();
    }

    @GetMapping("/securite/droits")
    public DroitsDto vue() {
        return droits.vue();
    }

    @PostMapping("/securite/droits/roles")
    public DroitsDto enregistrer(@Valid @RequestBody RoleSaisieDto dto) {
        return droits.enregistrer(dto);
    }

    @DeleteMapping("/securite/droits/roles/{id}")
    public DroitsDto supprimer(@PathVariable UUID id) {
        return droits.supprimer(id);
    }

    @PutMapping("/securite/droits/comptes/{utilisateurId}")
    public DroitsDto attribuer(@PathVariable UUID utilisateurId, @Valid @RequestBody AttributionDto dto) {
        return droits.attribuer(utilisateurId, dto.roleId());
    }

    @PutMapping("/securite/droits/comptes/{utilisateurId}/perimetre")
    public DroitsDto limiter(@PathVariable UUID utilisateurId, @Valid @RequestBody PerimetreDto dto) {
        return droits.limiter(utilisateurId, dto);
    }

    @PostMapping("/securite/droits/temporaires")
    public DroitsDto donner(@Valid @RequestBody DroitTemporaireSaisieDto dto) {
        return droits.donner(dto);
    }

    @DeleteMapping("/securite/droits/temporaires/{id}")
    public DroitsDto retirer(@PathVariable UUID id) {
        return droits.retirer(id);
    }
}
