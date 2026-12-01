package com.gestionscolaire.controller;

import com.gestionscolaire.dto.DevoirDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Devoir;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.MatiereRepository;
import com.gestionscolaire.service.DevoirService;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.util.FichierUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** CRUD administration/enseignant (un enseignant ne gère que ses propres devoirs - cf. SecurityService.verifierProprietaireDevoir). */
@RestController
@RequestMapping("/api/devoirs")
@RequiredArgsConstructor
public class DevoirController {

    private final DevoirService devoirService;
    private final MatiereRepository matiereRepository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final StorageService storageService;

    @GetMapping("/{id}")
    public DevoirDto findById(@PathVariable UUID id) {
        return toDto(devoirService.findById(id));
    }

    @GetMapping("/enseignant/{enseignantId}")
    public List<DevoirDto> findByEnseignant(@PathVariable UUID enseignantId) {
        return devoirService.findByEnseignant(enseignantId).stream().map(this::toDto).toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DevoirDto> create(@RequestParam String titre,
                                             @RequestParam(required = false) String consignes,
                                             @RequestParam UUID matiereId,
                                             @RequestParam UUID classeId,
                                             @RequestParam UUID enseignantId,
                                             @RequestParam UUID anneeScolaireId,
                                             @RequestParam(required = false) String dateLimite,
                                             @RequestParam(required = false) MultipartFile fichier) {
        Devoir devoir = construire(titre, consignes, matiereId, classeId, enseignantId, anneeScolaireId, dateLimite);
        Devoir cree = devoirService.create(devoir, fichier);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DevoirDto update(@PathVariable UUID id,
                             @RequestParam String titre,
                             @RequestParam(required = false) String consignes,
                             @RequestParam UUID matiereId,
                             @RequestParam UUID classeId,
                             @RequestParam UUID enseignantId,
                             @RequestParam UUID anneeScolaireId,
                             @RequestParam(required = false) String dateLimite,
                             @RequestParam(required = false) MultipartFile fichier) {
        Devoir devoir = construire(titre, consignes, matiereId, classeId, enseignantId, anneeScolaireId, dateLimite);
        return toDto(devoirService.update(id, devoir, fichier));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        devoirService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    /** Téléchargement du fichier de consignes (protégé par JWT, comme les supports de cours). */
    @GetMapping("/{id}/fichier-consigne")
    public ResponseEntity<byte[]> telechargerConsigne(@PathVariable UUID id) {
        Devoir devoir = devoirService.findById(id);
        if (devoir.getFichierConsigne() == null) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(devoir.getFichierConsigne());
        return ResponseEntity.ok()
                .contentType(FichierUtil.typeMedia(devoir.getFichierConsigne()))
                .header("Content-Disposition", "inline; filename=\"" + devoir.getNomFichierConsigne() + "\"")
                .body(contenu);
    }

    private Devoir construire(String titre, String consignes, UUID matiereId, UUID classeId, UUID enseignantId,
                               UUID anneeScolaireId, String dateLimite) {
        Devoir devoir = new Devoir();
        devoir.setTitre(titre);
        devoir.setConsignes(consignes);
        devoir.setMatiere(matiereRepository.findById(matiereId)
                .orElseThrow(() -> new ResourceNotFoundException("Matière", matiereId)));
        devoir.setClasse(classeRepository.findById(classeId)
                .orElseThrow(() -> new ResourceNotFoundException("Classe", classeId)));
        devoir.setEnseignant(enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant", enseignantId)));
        devoir.setAnneeScolaire(anneeScolaireRepository.findById(anneeScolaireId)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeScolaireId)));
        if (dateLimite != null && !dateLimite.isBlank()) {
            devoir.setDateLimite(LocalDateTime.parse(dateLimite));
        }
        return devoir;
    }

    private DevoirDto toDto(Devoir d) {
        return new DevoirDto(d.getId(), d.getTitre(), d.getConsignes(), d.getMatiere().getId(), d.getClasse().getId(),
                d.getEnseignant().getId(), d.getAnneeScolaire().getId(), d.getDateCreation(), d.getDateLimite(),
                d.getNomFichierConsigne(), d.getFichierConsigne() != null);
    }
}
