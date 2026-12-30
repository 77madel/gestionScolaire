package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.ExamenService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.web.ExamenDtos.ExamenDto;
import com.gestionscolaire.universite.web.ExamenDtos.ExamensDto;
import com.gestionscolaire.universite.web.ExamenDtos.OrganisationSaisieDto;
import com.gestionscolaire.universite.web.ExamenDtos.SurveillanceDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Organisation des examens, convocations, émargement et étiquettes. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class ExamenController {

    private final ExamenService examens;

    @GetMapping("/examens")
    public ExamensDto semestre(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return examens.semestre(annee, formation, semestre);
    }

    @PutMapping("/examens/{id}")
    public ExamenDto organiser(@PathVariable UUID id, @Valid @RequestBody OrganisationSaisieDto dto) {
        return examens.organiser(id, dto);
    }

    @PostMapping("/examens/{id}/publier")
    public ExamenDto publier(@PathVariable UUID id) {
        return examens.publier(id);
    }

    @DeleteMapping("/examens/{id}")
    public ExamenDto retirer(@PathVariable UUID id) {
        return examens.retirer(id);
    }

    @GetMapping("/examens/{id}/etiquettes")
    public ResponseEntity<byte[]> etiquettes(@PathVariable UUID id) {
        return pdf(examens.etiquettes(id));
    }

    @GetMapping("/examens/convocations")
    public ResponseEntity<byte[]> convocations(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre, @RequestParam int session) {
        return pdf(examens.convocations(annee, formation, semestre, session));
    }

    /** Toutes les salles, ou celle d'un surveillant. */
    @GetMapping("/examens/{id}/emargement")
    public ResponseEntity<byte[]> emargement(@PathVariable UUID id, @RequestParam(required = false) UUID salle) {
        return pdf(examens.emargement(id, salle));
    }

    @GetMapping("/mes-surveillances")
    public List<SurveillanceDto> mesSurveillances() {
        return examens.mesSurveillances();
    }

    @GetMapping("/mes-epreuves/convocation")
    public ResponseEntity<byte[]> maConvocation() {
        return pdf(examens.maConvocation());
    }

    private static ResponseEntity<byte[]> pdf(PlanningService.Document document) {
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }
}
