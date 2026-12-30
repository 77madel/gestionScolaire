package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.EquivalenceService;
import com.gestionscolaire.universite.service.PieceEtudiantService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.SyllabusService;
import com.gestionscolaire.universite.web.ProgrammeDtos.EquivalenceSaisieDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.EquivalencesDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.SyllabusDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.SyllabusSaisieDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/** Programmes détaillés des EC et UE reconnues aux étudiants (EF-MAQ-09, EF-ADM-10). */
@RestController
@RequestMapping("/api/universite")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class ProgrammeController {

    private final SyllabusService syllabus;
    private final EquivalenceService equivalences;

    @GetMapping("/syllabus/{ecId}")
    public SyllabusDto programme(@PathVariable UUID ecId) {
        return syllabus.lire(ecId);
    }

    @PutMapping("/syllabus/{ecId}")
    public SyllabusDto enregistrer(@PathVariable UUID ecId, @Valid @RequestBody SyllabusSaisieDto dto) {
        return syllabus.enregistrer(ecId, dto);
    }

    @GetMapping("/syllabus/{ecId}/pdf")
    public ResponseEntity<byte[]> fiche(@PathVariable UUID ecId) {
        return pdf(syllabus.fiche(ecId));
    }

    @GetMapping("/maquettes/{id}/syllabus")
    public ResponseEntity<byte[]> livret(@PathVariable UUID id) {
        return pdf(syllabus.livret(id));
    }

    @GetMapping("/inscriptions/{id}/equivalences")
    public EquivalencesDto equivalences(@PathVariable UUID id) {
        return equivalences.lister(id);
    }

    @GetMapping("/inscriptions/{id}/equivalences/{equivalenceId}/fichier")
    public ResponseEntity<byte[]> decision(@PathVariable UUID id, @PathVariable UUID equivalenceId) {
        PieceEtudiantService.Fichier f = equivalences.fichier(id, equivalenceId);
        return Telechargement.reponse(f.nom(), MediaTypeFactory.getMediaType(f.chemin()).orElse(MediaType.APPLICATION_OCTET_STREAM), f.contenu());
    }

    @PostMapping(value = "/equivalences", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public EquivalencesDto reconnaitre(@Valid @RequestPart EquivalenceSaisieDto decision, @RequestPart(required = false) MultipartFile fichier) {
        return equivalences.enregistrer(decision, fichier);
    }

    @DeleteMapping("/equivalences/{inscriptionId}/{id}")
    public EquivalencesDto retirer(@PathVariable UUID inscriptionId, @PathVariable UUID id) {
        return equivalences.retirer(inscriptionId, id);
    }

    @DeleteMapping("/equivalences/{inscriptionId}/{id}/{ligneId}")
    public EquivalencesDto retirerUe(@PathVariable UUID inscriptionId, @PathVariable UUID id, @PathVariable UUID ligneId) {
        return equivalences.retirerUe(inscriptionId, id, ligneId);
    }

    private static ResponseEntity<byte[]> pdf(PlanningService.Document document) {
        return Telechargement.reponse(document.nom(), MediaType.APPLICATION_PDF, document.contenu());
    }
}
