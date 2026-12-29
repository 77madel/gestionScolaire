package com.gestionscolaire.acces;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.acces.SecuriteDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Sécurité et journal de l'établissement, réservés à la direction (EF-SEC-04 à 09). */
@RestController
@RequestMapping({"/api/securite", "/api/universite/securite"})
@RequiredArgsConstructor
public class SecuriteController {

    private final SecuriteService securite;

    @GetMapping
    public SecuriteDto vue() {
        return securite.vue();
    }

    @PutMapping("/reglage")
    public SecuriteDto regler(@Valid @RequestBody ReglageSecuriteDto dto) {
        return securite.regler(dto);
    }

    @DeleteMapping("/doubles/{utilisateurId}")
    public SecuriteDto reinitialiser(@PathVariable UUID utilisateurId) {
        return securite.reinitialiser(utilisateurId);
    }

    @GetMapping("/sessions")
    public List<SessionDto> sessions() {
        return securite.sessions();
    }

    @DeleteMapping("/sessions/{utilisateurId}")
    public List<SessionDto> fermer(@PathVariable UUID utilisateurId) {
        return securite.fermer(utilisateurId);
    }

    @GetMapping("/journal/actions")
    public List<String> actions() {
        return securite.actions();
    }

    @GetMapping("/journal")
    public JournalDto journal(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                              @RequestParam(required = false) String action, @RequestParam(required = false) String recherche, @RequestParam(defaultValue = "0") int page) {
        return securite.journal(du, au, action, recherche, page);
    }

    @GetMapping("/journal/export")
    public ResponseEntity<byte[]> exporter(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                                           @RequestParam(required = false) String action, @RequestParam(required = false) String recherche) {
        return Telechargement.reponse("journal-" + du + "-" + au + ".xlsx", Telechargement.EXCEL, securite.exporter(du, au, action, recherche));
    }
}
