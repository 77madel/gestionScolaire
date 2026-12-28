package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.ContenuCoursService;
import com.gestionscolaire.universite.service.CoursUniversitaireService;
import com.gestionscolaire.universite.service.DevoirCoursService;
import com.gestionscolaire.universite.web.CoursDtos.CoursDto;
import com.gestionscolaire.universite.web.CoursDtos.EspaceCoursDto;
import lombok.RequiredArgsConstructor;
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

import java.util.List;
import java.util.UUID;

/** Cours suivis par l'étudiant connecté (EF-CRS-02 et 05). */
@RestController
@RequestMapping("/api/universite/mes-cours")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MesCoursController {

    private final CoursUniversitaireService cours;
    private final ContenuCoursService contenus;
    private final DevoirCoursService devoirs;

    @GetMapping
    public List<CoursDto> miens() {
        return cours.suivis();
    }

    @GetMapping("/{annee}/{ec}")
    public EspaceCoursDto un(@PathVariable UUID annee, @PathVariable UUID ec) {
        return cours.pourEtudiant(annee, ec);
    }

    @GetMapping("/supports/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return PresenceController.reponse(contenus.fichierPourEtudiant(id));
    }

    @GetMapping("/devoirs/{id}/fichier")
    public ResponseEntity<byte[]> sujet(@PathVariable UUID id) {
        return PresenceController.reponse(devoirs.sujet(id, true));
    }

    @PostMapping("/devoirs/{id}/depot")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceCoursDto remettre(@PathVariable UUID id, @RequestParam(required = false) String commentaire, @RequestParam MultipartFile fichier) {
        return devoirs.remettre(id, commentaire, fichier);
    }

    @GetMapping("/depots/{id}/fichier")
    public ResponseEntity<byte[]> monTravail(@PathVariable UUID id) {
        return PresenceController.reponse(devoirs.monTravail(id));
    }

    @GetMapping("/depots/{id}/accuse")
    public ResponseEntity<byte[]> accuse(@PathVariable UUID id) {
        return PlanningController.reponse(devoirs.accuse(id), false);
    }
}
