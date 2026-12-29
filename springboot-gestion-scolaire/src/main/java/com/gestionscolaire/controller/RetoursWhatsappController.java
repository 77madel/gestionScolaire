package com.gestionscolaire.controller;

import com.gestionscolaire.messages.RetoursWhatsapp;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Adresse donnée à Meta : accusés de réception et réponses des familles. */
@RestController
@RequestMapping("/api/public/whatsapp")
@RequiredArgsConstructor
public class RetoursWhatsappController {

    private final RetoursWhatsapp retours;

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verifier(@RequestParam("hub.mode") String mode, @RequestParam("hub.verify_token") String mot, @RequestParam("hub.challenge") String defi) {
        return "subscribe".equals(mode) && defi.matches("\\w{1,100}") && retours.adresseReconnue(mot) ? ResponseEntity.ok(defi) : ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    @PostMapping
    public ResponseEntity<Void> recevoir(@RequestBody byte[] corps, @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature) {
        return ResponseEntity.status(retours.recevoir(corps, signature) ? HttpStatus.OK : HttpStatus.FORBIDDEN).build();
    }
}
