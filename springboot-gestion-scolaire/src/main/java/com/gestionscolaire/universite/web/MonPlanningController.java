package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.MonPlanningService;
import com.gestionscolaire.universite.web.PlanningDtos.PlanningDto;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Emploi du temps de l'étudiant ou de l'enseignant connecté. */
@RestController
@RequestMapping("/api/universite/mon-planning")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MonPlanningController {

    private final MonPlanningService service;

    @GetMapping
    public PlanningDto planning(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return service.lister(du, au);
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return PlanningController.reponse(service.document(du, au, false), false);
    }

    @GetMapping("/calendrier")
    public ResponseEntity<byte[]> calendrier(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return PlanningController.reponse(service.document(du, au, true), true);
    }
}
