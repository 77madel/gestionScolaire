package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.AdmissionService.Fichier;
import com.gestionscolaire.universite.service.AppelService;
import com.gestionscolaire.universite.service.AssiduiteService;
import com.gestionscolaire.universite.service.JustificatifService;
import com.gestionscolaire.universite.web.PresenceDtos.AppelSaisieDto;
import com.gestionscolaire.universite.web.PresenceDtos.AssiduiteSemestreDto;
import com.gestionscolaire.universite.web.PresenceDtos.DecisionJustificatifDto;
import com.gestionscolaire.universite.web.PresenceDtos.FeuilleAppelDto;
import com.gestionscolaire.universite.web.PresenceDtos.JustificatifDto;
import com.gestionscolaire.universite.web.PresenceDtos.ReglagePresenceDto;
import com.gestionscolaire.universite.web.PresenceDtos.SeanceAppelDto;
import com.gestionscolaire.universite.web.ScolariteDto.MotifDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Appel des séances, assiduité et justificatifs. */
@RestController
@RequestMapping("/api/universite/presences")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class PresenceController {

    private final AppelService appels;
    private final AssiduiteService assiduite;
    private final JustificatifService justificatifs;

    @GetMapping("/seances")
    public List<SeanceAppelDto> seances(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jour) {
        return appels.lister(jour);
    }

    @GetMapping("/seances/{id}")
    public FeuilleAppelDto feuille(@PathVariable UUID id) {
        return appels.feuille(id);
    }

    @PutMapping("/seances/{id}")
    public FeuilleAppelDto enregistrer(@PathVariable UUID id, @Valid @RequestBody AppelSaisieDto dto) {
        return appels.enregistrer(id, dto);
    }

    @PostMapping("/seances/{id}/effacer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void effacer(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        appels.effacer(id, dto.motif());
    }

    @GetMapping("/seances/{id}/emargement")
    public ResponseEntity<byte[]> emargement(@PathVariable UUID id) {
        return PlanningController.reponse(appels.emargement(id), false);
    }

    @GetMapping("/assiduite")
    public AssiduiteSemestreDto semestre(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return assiduite.semestre(annee, formation, semestre);
    }

    @GetMapping("/reglage")
    public ReglagePresenceDto reglage() {
        return assiduite.reglage();
    }

    @PutMapping("/reglage")
    public ReglagePresenceDto regler(@Valid @RequestBody ReglagePresenceDto dto) {
        return assiduite.regler(dto);
    }

    @GetMapping("/justificatifs")
    public List<JustificatifDto> justificatifs() {
        return justificatifs.lister();
    }

    @PostMapping("/justificatifs")
    @ResponseStatus(HttpStatus.CREATED)
    public JustificatifDto enregistrerJustificatif(@RequestParam String matricule, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin, @RequestParam String motif,
                                                   @RequestParam(required = false) MultipartFile fichier) {
        return justificatifs.enregistrer(matricule, debut, fin, motif, fichier);
    }

    @PostMapping("/justificatifs/{id}/decision")
    public JustificatifDto decider(@PathVariable UUID id, @Valid @RequestBody DecisionJustificatifDto dto) {
        return justificatifs.decider(id, dto);
    }

    @GetMapping("/justificatifs/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return reponse(justificatifs.fichier(id));
    }

    static ResponseEntity<byte[]> reponse(Fichier fichier) {
        return Telechargement.reponse(fichier.nom(), MediaTypeFactory.getMediaType(fichier.chemin()).orElse(MediaType.APPLICATION_OCTET_STREAM), fichier.contenu());
    }
}
