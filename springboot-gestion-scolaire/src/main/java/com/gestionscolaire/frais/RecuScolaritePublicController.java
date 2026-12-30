package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.RecuPublicDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** Vérification d'un reçu d'école par son QR code, sans compte (FRA-05). */
@RestController
@RequestMapping("/api/public/recus-scolarite")
@RequiredArgsConstructor
public class RecuScolaritePublicController {

    private final EncaissementService service;

    @GetMapping("/{code}")
    public RecuPublicDto verifier(@PathVariable String code) {
        return service.verifier(code);
    }
}
