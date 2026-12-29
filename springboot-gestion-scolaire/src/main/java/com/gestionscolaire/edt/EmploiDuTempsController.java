package com.gestionscolaire.edt;

import com.gestionscolaire.dto.EdtDtos.*;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.pdf.EmploiDuTempsPdfGenerator.PointDeVue;
import com.gestionscolaire.web.Telechargement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Composer et publier l'emploi du temps des écoles, régler les horaires, noter les changements d'un jour. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class EmploiDuTempsController {

    private final EmploiDuTempsService emplois;
    private final HoraireService horaires;
    private final DisponibiliteService disponibilites;
    private final RemplacementService remplacements;

    @GetMapping("/emplois-du-temps")
    public List<VersionDto> versions(@RequestParam UUID anneeScolaireId) {
        return emplois.versions(anneeScolaireId);
    }

    @PostMapping("/emplois-du-temps/projet")
    @ResponseStatus(HttpStatus.CREATED)
    public VersionDto preparer(@RequestParam UUID anneeScolaireId, @RequestParam(required = false) UUID origineId) {
        return emplois.preparer(anneeScolaireId, origineId);
    }

    @DeleteMapping("/emplois-du-temps/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        emplois.supprimer(id);
    }

    @GetMapping("/emplois-du-temps/{id}/cours")
    public List<CoursDto> cours(@PathVariable UUID id) {
        return emplois.cours(id);
    }

    @GetMapping("/emplois-du-temps/{id}/controle")
    public ControleDto controler(@PathVariable UUID id) {
        return emplois.controler(id);
    }

    @PostMapping("/emplois-du-temps/{id}/generer")
    public ResultatGenerationDto generer(@PathVariable UUID id, @Valid @RequestBody GenerationDto dto) {
        return emplois.generer(id, dto);
    }

    @PostMapping("/emplois-du-temps/{id}/publier")
    public VersionDto publier(@PathVariable UUID id, @Valid @RequestBody PublicationDto dto) {
        return emplois.publier(id, dto);
    }

    @PostMapping("/emplois-du-temps/{id}/cours")
    @ResponseStatus(HttpStatus.CREATED)
    public List<CoursDto> ajouter(@PathVariable UUID id, @Valid @RequestBody CoursSaisieDto dto) {
        return emplois.ajouter(id, dto);
    }

    @PutMapping("/emplois-du-temps/{id}/cours/{coursId}")
    public List<CoursDto> modifier(@PathVariable UUID id, @PathVariable UUID coursId, @Valid @RequestBody CoursSaisieDto dto) {
        return emplois.modifier(id, coursId, dto);
    }

    @DeleteMapping("/emplois-du-temps/{id}/cours/{coursId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(@PathVariable UUID id, @PathVariable UUID coursId) {
        emplois.retirer(id, coursId);
    }

    /** vue : classe, enseignant ou salle. */
    @GetMapping("/export/edt/{vue}/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable String vue, @PathVariable UUID id, @RequestParam UUID anneeScolaireId) {
        PointDeVue choix = Arrays.stream(PointDeVue.values()).filter(v -> v.name().equalsIgnoreCase(vue)).findFirst().orElseThrow(() -> new ResourceNotFoundException("Emploi du temps", id));
        return Telechargement.reponse("emploi-du-temps.pdf", MediaType.APPLICATION_PDF, emplois.pdf(choix, id, anneeScolaireId));
    }

    @GetMapping("/grilles-horaires")
    public List<GrilleDto> horaires() {
        return horaires.lister();
    }

    @PutMapping("/grilles-horaires")
    public List<GrilleDto> regler(@Valid @RequestBody GrilleDto dto) {
        return horaires.enregistrer(dto);
    }

    @DeleteMapping("/grilles-horaires/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerHoraires(@PathVariable UUID id) {
        horaires.supprimer(id);
    }

    @GetMapping("/disponibilites/{enseignantId}")
    public List<DisponibiliteDto> disponibilites(@PathVariable UUID enseignantId, @RequestParam UUID anneeScolaireId) {
        return disponibilites.lire(enseignantId, anneeScolaireId);
    }

    @PutMapping("/disponibilites/{enseignantId}")
    public List<DisponibiliteDto> regler(@PathVariable UUID enseignantId, @RequestParam UUID anneeScolaireId, @Valid @RequestBody List<@Valid DisponibiliteDto> dtos) {
        return disponibilites.enregistrer(enseignantId, anneeScolaireId, dtos);
    }

    @GetMapping("/remplacements")
    public List<ModificationDto> changements(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return remplacements.lister(debut, fin);
    }

    @GetMapping("/remplacements/cours")
    public List<CoursTouchesDto> coursTouches(@RequestParam UUID enseignantId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return remplacements.coursTouches(enseignantId, debut, fin);
    }

    @PostMapping("/remplacements")
    public List<ModificationDto> noterAbsence(@Valid @RequestBody AbsenceEnseignantDto dto) {
        return remplacements.noterAbsence(dto);
    }

    @PostMapping("/remplacements/deplacement")
    public List<ModificationDto> deplacer(@Valid @RequestBody DeplacementDto dto) {
        return remplacements.deplacer(dto);
    }

    @DeleteMapping("/remplacements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annuler(@PathVariable UUID id) {
        remplacements.annuler(id);
    }
}
