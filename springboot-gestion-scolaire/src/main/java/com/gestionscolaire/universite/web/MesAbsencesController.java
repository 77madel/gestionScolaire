package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.AssiduiteService;
import com.gestionscolaire.universite.service.JustificatifService;
import com.gestionscolaire.universite.web.PresenceDtos.JustificatifDto;
import com.gestionscolaire.universite.web.PresenceDtos.MesAbsencesDto;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

/** Absences et justificatifs de l'étudiant connecté. */
@RestController
@RequestMapping("/api/universite/mes-absences")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MesAbsencesController {

    private final AssiduiteService assiduite;
    private final JustificatifService justificatifs;

    @GetMapping
    public MesAbsencesDto miennes() {
        return assiduite.miennes();
    }

    @PostMapping("/justificatifs")
    @ResponseStatus(HttpStatus.CREATED)
    public JustificatifDto deposer(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin, @RequestParam String motif,
                                   @RequestParam(required = false) MultipartFile fichier) {
        return justificatifs.deposer(debut, fin, motif, fichier);
    }

    @GetMapping("/justificatifs/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return PresenceController.reponse(justificatifs.monFichier(id));
    }
}
