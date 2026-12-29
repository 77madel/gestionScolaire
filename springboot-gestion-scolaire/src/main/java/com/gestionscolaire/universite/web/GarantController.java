package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.GarantService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.web.FinanceDtos.MonCompteDto;
import com.gestionscolaire.universite.web.GarantDtos.AccordDto;
import com.gestionscolaire.universite.web.GarantDtos.EtudiantGarantDto;
import com.gestionscolaire.universite.web.GarantDtos.EtudiantSuiviDto;
import com.gestionscolaire.universite.web.GarantDtos.GarantDto;
import com.gestionscolaire.universite.web.GarantDtos.GarantSaisieDto;
import com.gestionscolaire.universite.web.GarantDtos.MonGarantDto;
import com.gestionscolaire.universite.web.GarantDtos.ReglageGarantDto;
import com.gestionscolaire.universite.web.JuryDtos.MonResultatDto;
import com.gestionscolaire.universite.web.PresenceDtos.MesAbsencesDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Garants : tenus par la scolarité, autorisés par l'étudiant, qui suivent ses résultats, ses paiements et ses absences (EF-POR-03). */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class GarantController {

    private final GarantService garants;

    // --- Scolarité ---

    @GetMapping("/garants")
    public List<GarantDto> lister() {
        return garants.lister();
    }

    @GetMapping("/garants/etudiant")
    public EtudiantGarantDto etudiant(@RequestParam String matricule) {
        return garants.chercher(matricule);
    }

    @PostMapping("/garants")
    @ResponseStatus(HttpStatus.CREATED)
    public GarantDto creer(@Valid @RequestBody GarantSaisieDto dto) {
        return garants.creer(dto);
    }

    @PutMapping("/garants/{id}/accord")
    public GarantDto accordEcrit(@PathVariable UUID id, @RequestBody AccordDto dto) {
        return garants.accordEcrit(id, dto);
    }

    /** Nouveau lien pour choisir le mot de passe. */
    @PostMapping("/garants/{id}/activation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void renvoyerActivation(@PathVariable UUID id) {
        garants.renvoyerActivation(id);
    }

    @DeleteMapping("/garants/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(@PathVariable UUID id) {
        garants.retirer(id);
    }

    @GetMapping("/reglage-garants")
    public ReglageGarantDto reglage() {
        return garants.reglage();
    }

    @PutMapping("/reglage-garants")
    public ReglageGarantDto regler(@Valid @RequestBody ReglageGarantDto dto) {
        return garants.regler(dto);
    }

    // --- Étudiant ---

    @GetMapping("/mes-garants")
    public List<MonGarantDto> miens() {
        return garants.miens();
    }

    @PutMapping("/mes-garants/{id}")
    public MonGarantDto autoriser(@PathVariable UUID id, @RequestBody AccordDto dto) {
        return garants.autoriser(id, dto);
    }

    // --- Garant ---

    @GetMapping("/garant/etudiants")
    public List<EtudiantSuiviDto> suivis() {
        return garants.suivis();
    }

    @GetMapping("/garant/etudiants/{id}/resultats")
    public List<MonResultatDto> resultats(@PathVariable UUID id) {
        return garants.resultats(id);
    }

    @GetMapping("/garant/etudiants/{id}/paiements")
    public List<MonCompteDto> paiements(@PathVariable UUID id) {
        return garants.paiements(id);
    }

    @GetMapping("/garant/etudiants/{id}/paiements/{inscriptionId}/{versementId}/recu")
    public ResponseEntity<byte[]> recu(@PathVariable UUID id, @PathVariable UUID inscriptionId, @PathVariable UUID versementId) {
        PlanningService.Document d = garants.recu(id, inscriptionId, versementId);
        return Telechargement.reponse(d.nom(), MediaType.APPLICATION_PDF, d.contenu());
    }

    @GetMapping("/garant/etudiants/{id}/absences")
    public MesAbsencesDto absences(@PathVariable UUID id) {
        return garants.absences(id);
    }
}
