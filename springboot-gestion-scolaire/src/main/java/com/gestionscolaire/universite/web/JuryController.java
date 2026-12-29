package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.JuryService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.ReleveService;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglesEvaluationDto;
import com.gestionscolaire.universite.web.JuryDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

/** Jurys, procès-verbaux, résultats et relevés de notes. */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class JuryController {

    private final JuryService jurys;
    private final ReleveService releves;

    @GetMapping("/jurys")
    public JurysDto semestre(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return jurys.semestre(annee, formation, semestre);
    }

    @GetMapping("/jurys/miens")
    public List<JuryDto> miens() {
        return jurys.miens();
    }

    @PutMapping("/jurys")
    public JuryDto constituer(@Valid @RequestBody JurySaisieDto dto) {
        return jurys.constituer(dto);
    }

    @GetMapping("/jurys/{id}")
    public DeliberationDto deliberation(@PathVariable UUID id) {
        return jurys.deliberation(id);
    }

    @PostMapping("/jurys/{id}/ouvrir")
    public DeliberationDto ouvrir(@PathVariable UUID id) {
        return jurys.ouvrir(id);
    }

    @PostMapping("/jurys/{id}/suspendre")
    public JuryDto suspendre(@PathVariable UUID id) {
        return jurys.suspendre(id);
    }

    @PutMapping("/jurys/{id}/points")
    public EtudiantJuryDto ajouterPoints(@PathVariable UUID id, @Valid @RequestBody PointsSaisieDto dto) {
        return jurys.ajouterPoints(id, dto);
    }

    @PutMapping("/jurys/{id}/decisions")
    public EtudiantJuryDto decider(@PathVariable UUID id, @Valid @RequestBody DecisionSaisieDto dto) {
        return jurys.decider(id, dto);
    }

    @PostMapping("/jurys/{id}/confirmer")
    public DeliberationDto confirmer(@PathVariable UUID id) {
        return jurys.confirmer(id);
    }

    @PostMapping("/jurys/{id}/simuler")
    public SimulationDto simuler(@PathVariable UUID id, @Valid @RequestBody ReglesEvaluationDto regles) {
        return jurys.simuler(id, regles);
    }

    @PostMapping("/jurys/{id}/signer")
    public JuryDto signer(@PathVariable UUID id) {
        return jurys.signer(id);
    }

    @PostMapping("/jurys/{id}/publier")
    public JuryDto publier(@PathVariable UUID id, @RequestBody PublicationDto dto) {
        return jurys.publier(id, dto.le());
    }

    @PostMapping("/jurys/{id}/rouvrir")
    public JuryDto rouvrir(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return jurys.rouvrir(id, dto.motif());
    }

    @GetMapping("/proces-verbaux/{id}")
    public PvDto pv(@PathVariable UUID id) {
        return jurys.pv(id);
    }

    @GetMapping("/proces-verbaux/{id}/pdf")
    public ResponseEntity<byte[]> pvPdf(@PathVariable UUID id) {
        return pdf(jurys.pvPdf(id));
    }

    @PostMapping("/releves")
    public ResponseEntity<byte[]> releves(@Valid @RequestBody RelevesSaisieDto dto) {
        return pdf(releves.editer(dto));
    }

    @GetMapping("/mes-resultats")
    public List<MonResultatDto> mesResultats() {
        return jurys.mesResultats();
    }

    private static ResponseEntity<byte[]> pdf(PlanningService.Document document) {
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }
}
