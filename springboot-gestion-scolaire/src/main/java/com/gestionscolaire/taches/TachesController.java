package com.gestionscolaire.taches;

import com.gestionscolaire.taches.TachesDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Tâches automatiques de l'école, pour la direction. */
@RestController
@RequestMapping("/api/automatismes")
@RequiredArgsConstructor
class TachesController {

    private final SuiviTaches suivi;

    @GetMapping
    List<TacheDto> lister() {
        return suivi.lister();
    }

    @PutMapping("/{tache}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void regler(@PathVariable TacheAuto tache, @Valid @RequestBody ActivationDto dto) {
        suivi.regler(tache, dto.active());
    }
}
