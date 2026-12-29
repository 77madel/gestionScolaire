package com.gestionscolaire.acces;

import com.gestionscolaire.acces.DroitsEcoleDtos.*;
import com.gestionscolaire.model.enums.Role;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

/** La direction règle les droits de l'école ; chacun lit les siens pour que l'écran ne montre que ce qui lui est ouvert. */
@RestController
@RequestMapping("/api/droits")
@RequiredArgsConstructor
public class DroitsEcoleController {

    private final DroitsEcoleService droits;

    @GetMapping("/moi")
    public Set<DroitEcole> moi() {
        return droits.moi();
    }

    @GetMapping
    public DroitsEcoleDto vue() {
        return droits.vue();
    }

    @PutMapping("/roles/{role}")
    public DroitsEcoleDto regler(@PathVariable Role role, @Valid @RequestBody RoleSaisieDto dto) {
        return droits.regler(role, dto.droits());
    }

    /** Rend au rôle ses droits par défaut. */
    @DeleteMapping("/roles/{role}")
    public DroitsEcoleDto retablir(@PathVariable Role role) {
        return droits.retablir(role);
    }

    @PutMapping("/personnes/{id}/roles")
    public DroitsEcoleDto ajouterRoles(@PathVariable UUID id, @Valid @RequestBody RolesAjoutesDto dto) {
        return droits.ajouterRoles(id, dto.roles());
    }

    @PostMapping("/personnes/{id}")
    public DroitsEcoleDto excepter(@PathVariable UUID id, @Valid @RequestBody DroitPersonneSaisieDto dto) {
        return droits.excepter(id, dto);
    }

    @DeleteMapping("/personnes/{id}/{droit}")
    public DroitsEcoleDto retirer(@PathVariable UUID id, @PathVariable DroitEcole droit) {
        return droits.retirer(id, droit);
    }
}
