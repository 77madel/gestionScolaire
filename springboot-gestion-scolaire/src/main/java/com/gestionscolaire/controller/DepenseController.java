package com.gestionscolaire.controller;

import com.gestionscolaire.dto.DepenseDto;
import com.gestionscolaire.dto.StatistiqueDepenseDto;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Depense;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.service.DepenseService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * Suivi des dépenses de l'établissement (salaires, factures, fournitures, entretien...) - cf.
 * signalement "pas de partie dédiée aux dépenses, seulement les paiements reçus des élèves".
 * Réservé à l'administration/au secrétariat : données financières sensibles.
 */
@RestController
@RequestMapping("/api/depenses")
@RequiredArgsConstructor
@org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE')")
public class DepenseController {

    private final DepenseService depenseService;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final StorageService storageService;

    @GetMapping
    public List<DepenseDto> findByAnneeScolaire(@RequestParam UUID anneeScolaireId) {
        return depenseService.findByAnneeScolaire(anneeScolaireId).stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public DepenseDto findById(@PathVariable UUID id) {
        return toDto(depenseService.findById(id));
    }

    @GetMapping("/statistiques")
    public StatistiqueDepenseDto statistiques(@RequestParam UUID anneeScolaireId) {
        return depenseService.statistiques(anneeScolaireId);
    }

    @PostMapping
    public ResponseEntity<DepenseDto> create(@Valid @RequestBody DepenseDto dto) {
        Depense cree = depenseService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    @PutMapping("/{id}")
    public DepenseDto update(@PathVariable UUID id, @Valid @RequestBody DepenseDto dto) {
        return toDto(depenseService.update(id, toEntity(dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        depenseService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id}/justificatif", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DepenseDto uploaderJustificatif(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(depenseService.uploaderJustificatif(id, fichier));
    }

    @GetMapping("/{id}/justificatif")
    public ResponseEntity<byte[]> telechargerJustificatif(@PathVariable UUID id) {
        Depense depense = depenseService.findById(id);
        if (depense.getCheminJustificatif() == null) {
            return ResponseEntity.noContent().build();
        }
        byte[] contenu = storageService.lire(depense.getCheminJustificatif());
        return ResponseEntity.ok()
                .contentType(typeMedia(depense.getCheminJustificatif()))
                .header("Content-Disposition", "inline; filename=\"" + depense.getNomFichierJustificatif() + "\"")
                .body(contenu);
    }

    private MediaType typeMedia(String chemin) {
        String c = chemin.toLowerCase();
        if (c.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (c.endsWith(".png")) return MediaType.IMAGE_PNG;
        return MediaType.IMAGE_JPEG;
    }

    private Depense toEntity(DepenseDto dto) {
        Depense d = new Depense();
        d.setId(dto.id());
        d.setAnneeScolaire(anneeScolaireRepository.findById(dto.anneeScolaireId())
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", dto.anneeScolaireId())));
        d.setCategorie(dto.categorie());
        d.setLibelle(dto.libelle());
        d.setMontant(dto.montant());
        d.setDateDepense(dto.dateDepense());
        d.setBeneficiaire(dto.beneficiaire());
        return d;
    }

    private DepenseDto toDto(Depense d) {
        return new DepenseDto(d.getId(), d.getAnneeScolaire().getId(), d.getCategorie(), d.getLibelle(),
                d.getMontant(), d.getDateDepense(), d.getBeneficiaire(), d.getNomFichierJustificatif());
    }
}
