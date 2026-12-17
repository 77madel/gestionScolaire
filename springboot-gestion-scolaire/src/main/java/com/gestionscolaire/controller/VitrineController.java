package com.gestionscolaire.controller;

import com.gestionscolaire.dto.AtoutVitrineDto;
import com.gestionscolaire.dto.CampusDto;
import com.gestionscolaire.dto.ChiffreCleVitrineDto;
import com.gestionscolaire.dto.FormationVitrineDto;
import com.gestionscolaire.model.AtoutVitrine;
import com.gestionscolaire.model.EmplacementImageVitrine;
import com.gestionscolaire.model.FormationVitrine;
import com.gestionscolaire.dto.MembreEquipeVitrineDto;
import com.gestionscolaire.dto.PartenaireVitrineDto;
import com.gestionscolaire.dto.TemoignageVitrineDto;
import com.gestionscolaire.model.Campus;
import com.gestionscolaire.model.ChiffreCleVitrine;
import com.gestionscolaire.model.MembreEquipeVitrine;
import com.gestionscolaire.model.PartenaireVitrine;
import com.gestionscolaire.model.PhotoAccueilVitrine;
import com.gestionscolaire.dto.PhotoAccueilVitrineDto;
import com.gestionscolaire.model.TemoignageVitrine;
import com.gestionscolaire.service.VitrineService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Contenu éditable du site vitrine (campus, chiffres clés, équipe de direction, témoignages,
 * partenaires) - écriture réservée ADMIN+SECRETARIAT, cf. SecurityConfig. Pas de @PreAuthorize ici,
 * toute la sécurité vient de SecurityConfig (même convention que NiveauController).
 */
@RestController
@RequestMapping("/api/vitrine")
@RequiredArgsConstructor
public class VitrineController {

    private final VitrineService vitrineService;

    // --- Campus ---

    @GetMapping("/campus")
    public List<CampusDto> findAllCampus() {
        return vitrineService.findAllCampus().stream().map(this::toDto).toList();
    }

    @PostMapping("/campus")
    public ResponseEntity<CampusDto> createCampus(@Valid @RequestBody CampusDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(vitrineService.createCampus(toEntity(dto))));
    }

    @PutMapping("/campus/{id}")
    public CampusDto updateCampus(@PathVariable UUID id, @Valid @RequestBody CampusDto dto) {
        return toDto(vitrineService.updateCampus(id, toEntity(dto)));
    }

    @DeleteMapping("/campus/{id}")
    public ResponseEntity<Void> deleteCampus(@PathVariable UUID id) {
        vitrineService.deleteCampus(id);
        return ResponseEntity.noContent().build();
    }

    // --- Chiffres clés ---

    @GetMapping("/chiffres-cles")
    public List<ChiffreCleVitrineDto> findAllChiffresCles() {
        return vitrineService.findAllChiffresCles().stream().map(this::toDto).toList();
    }

    @PostMapping("/chiffres-cles")
    public ResponseEntity<ChiffreCleVitrineDto> createChiffreCle(@Valid @RequestBody ChiffreCleVitrineDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(vitrineService.createChiffreCle(toEntity(dto))));
    }

    @PutMapping("/chiffres-cles/{id}")
    public ChiffreCleVitrineDto updateChiffreCle(@PathVariable UUID id, @Valid @RequestBody ChiffreCleVitrineDto dto) {
        return toDto(vitrineService.updateChiffreCle(id, toEntity(dto)));
    }

    @DeleteMapping("/chiffres-cles/{id}")
    public ResponseEntity<Void> deleteChiffreCle(@PathVariable UUID id) {
        vitrineService.deleteChiffreCle(id);
        return ResponseEntity.noContent().build();
    }

    // --- Équipe de direction ---

    @GetMapping("/equipe")
    public List<MembreEquipeVitrineDto> findAllEquipe() {
        return vitrineService.findAllEquipe().stream().map(this::toDto).toList();
    }

    @PostMapping("/equipe")
    public ResponseEntity<MembreEquipeVitrineDto> createMembreEquipe(@Valid @RequestBody MembreEquipeVitrineDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(vitrineService.createMembreEquipe(toEntity(dto))));
    }

    @PutMapping("/equipe/{id}")
    public MembreEquipeVitrineDto updateMembreEquipe(@PathVariable UUID id, @Valid @RequestBody MembreEquipeVitrineDto dto) {
        return toDto(vitrineService.updateMembreEquipe(id, toEntity(dto)));
    }

    @DeleteMapping("/equipe/{id}")
    public ResponseEntity<Void> deleteMembreEquipe(@PathVariable UUID id) {
        vitrineService.deleteMembreEquipe(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/equipe/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MembreEquipeVitrineDto uploaderPhotoMembreEquipe(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(vitrineService.uploaderPhotoMembreEquipe(id, fichier));
    }

    // --- Témoignages ---

    @GetMapping("/temoignages")
    public List<TemoignageVitrineDto> findAllTemoignages() {
        return vitrineService.findAllTemoignages().stream().map(this::toDto).toList();
    }

    @PostMapping("/temoignages")
    public ResponseEntity<TemoignageVitrineDto> createTemoignage(@Valid @RequestBody TemoignageVitrineDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(vitrineService.createTemoignage(toEntity(dto))));
    }

    @PutMapping("/temoignages/{id}")
    public TemoignageVitrineDto updateTemoignage(@PathVariable UUID id, @Valid @RequestBody TemoignageVitrineDto dto) {
        return toDto(vitrineService.updateTemoignage(id, toEntity(dto)));
    }

    @DeleteMapping("/temoignages/{id}")
    public ResponseEntity<Void> deleteTemoignage(@PathVariable UUID id) {
        vitrineService.deleteTemoignage(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/temoignages/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TemoignageVitrineDto uploaderPhotoTemoignage(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(vitrineService.uploaderPhotoTemoignage(id, fichier));
    }

    // --- Partenaires ---

    @GetMapping("/partenaires")
    public List<PartenaireVitrineDto> findAllPartenaires() {
        return vitrineService.findAllPartenaires().stream().map(this::toDto).toList();
    }

    @PostMapping("/partenaires")
    public ResponseEntity<PartenaireVitrineDto> createPartenaire(@Valid @RequestBody PartenaireVitrineDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(vitrineService.createPartenaire(toEntity(dto))));
    }

    @PutMapping("/partenaires/{id}")
    public PartenaireVitrineDto updatePartenaire(@PathVariable UUID id, @Valid @RequestBody PartenaireVitrineDto dto) {
        return toDto(vitrineService.updatePartenaire(id, toEntity(dto)));
    }

    @DeleteMapping("/partenaires/{id}")
    public ResponseEntity<Void> deletePartenaire(@PathVariable UUID id) {
        vitrineService.deletePartenaire(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/partenaires/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PartenaireVitrineDto uploaderLogoPartenaire(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(vitrineService.uploaderLogoPartenaire(id, fichier));
    }

    // --- Formations ---

    @GetMapping("/formations")
    public List<FormationVitrineDto> findAllFormations() {
        return vitrineService.findAllFormations().stream().map(this::toDto).toList();
    }

    @PostMapping("/formations")
    public ResponseEntity<FormationVitrineDto> createFormation(@Valid @RequestBody FormationVitrineDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(vitrineService.createFormation(toEntity(dto))));
    }

    @PutMapping("/formations/{id}")
    public FormationVitrineDto updateFormation(@PathVariable UUID id, @Valid @RequestBody FormationVitrineDto dto) {
        return toDto(vitrineService.updateFormation(id, toEntity(dto)));
    }

    @DeleteMapping("/formations/{id}")
    public ResponseEntity<Void> deleteFormation(@PathVariable UUID id) {
        vitrineService.deleteFormation(id);
        return ResponseEntity.noContent().build();
    }

    // --- Atouts ("Pourquoi nous choisir") ---

    @GetMapping("/atouts")
    public List<AtoutVitrineDto> findAllAtouts() {
        return vitrineService.findAllAtouts().stream().map(this::toDto).toList();
    }

    @PostMapping("/atouts")
    public ResponseEntity<AtoutVitrineDto> createAtout(@Valid @RequestBody AtoutVitrineDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(vitrineService.createAtout(toEntity(dto))));
    }

    @PutMapping("/atouts/{id}")
    public AtoutVitrineDto updateAtout(@PathVariable UUID id, @Valid @RequestBody AtoutVitrineDto dto) {
        return toDto(vitrineService.updateAtout(id, toEntity(dto)));
    }

    @DeleteMapping("/atouts/{id}")
    public ResponseEntity<Void> deleteAtout(@PathVariable UUID id) {
        vitrineService.deleteAtout(id);
        return ResponseEntity.noContent().build();
    }

    // --- Photos du site : hero, a-propos-1, a-propos-2, cta (cf. EmplacementImageVitrine) ---

    @PostMapping(value = "/images/{emplacement}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploaderImage(@PathVariable String emplacement,
                                                             @RequestParam("fichier") MultipartFile fichier) {
        EmplacementImageVitrine e = EmplacementImageVitrine.depuisCode(emplacement);
        if (e == null) return ResponseEntity.notFound().build();
        String chemin = e.lire(vitrineService.uploaderImage(e, fichier));
        return ResponseEntity.ok(Map.of("chemin", chemin));
    }

    @DeleteMapping("/images/{emplacement}")
    public ResponseEntity<Void> supprimerImage(@PathVariable String emplacement) {
        EmplacementImageVitrine e = EmplacementImageVitrine.depuisCode(emplacement);
        if (e == null) return ResponseEntity.notFound().build();
        vitrineService.supprimerImage(e);
        return ResponseEntity.noContent().build();
    }

    // --- Diaporama du bandeau d'accueil ---

    @GetMapping("/photos-accueil")
    public List<PhotoAccueilVitrineDto> findAllPhotosAccueil() {
        return vitrineService.findAllPhotosAccueil().stream().map(this::toDto).toList();
    }

    @PostMapping(value = "/photos-accueil", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoAccueilVitrineDto ajouterPhotoAccueil(@RequestParam("fichier") MultipartFile fichier) {
        return toDto(vitrineService.ajouterPhotoAccueil(fichier));
    }

    @PutMapping("/photos-accueil/ordre")
    public List<PhotoAccueilVitrineDto> reordonnerPhotosAccueil(@RequestBody List<UUID> ids) {
        return vitrineService.reordonnerPhotosAccueil(ids).stream().map(this::toDto).toList();
    }

    @DeleteMapping("/photos-accueil/{id}")
    public ResponseEntity<Void> deletePhotoAccueil(@PathVariable UUID id) {
        vitrineService.deletePhotoAccueil(id);
        return ResponseEntity.noContent().build();
    }

    // --- Mapping ---

    private PhotoAccueilVitrineDto toDto(PhotoAccueilVitrine p) {
        return new PhotoAccueilVitrineDto(p.getId(), p.getChemin(), p.getOrdre());
    }

    private FormationVitrine toEntity(FormationVitrineDto dto) {
        return FormationVitrine.builder().id(dto.id()).titre(dto.titre()).description(dto.description())
                .ordre(dto.ordre()).build();
    }

    private FormationVitrineDto toDto(FormationVitrine f) {
        return new FormationVitrineDto(f.getId(), f.getTitre(), f.getDescription(), f.getOrdre());
    }

    private AtoutVitrine toEntity(AtoutVitrineDto dto) {
        return AtoutVitrine.builder().id(dto.id()).titre(dto.titre()).description(dto.description())
                .ordre(dto.ordre()).build();
    }

    private AtoutVitrineDto toDto(AtoutVitrine a) {
        return new AtoutVitrineDto(a.getId(), a.getTitre(), a.getDescription(), a.getOrdre());
    }

    private Campus toEntity(CampusDto dto) {
        return Campus.builder().id(dto.id()).nom(dto.nom()).adresse(dto.adresse())
                .telephone(dto.telephone()).lienGoogleMaps(dto.lienGoogleMaps()).ordre(dto.ordre()).build();
    }

    private CampusDto toDto(Campus c) {
        return new CampusDto(c.getId(), c.getNom(), c.getAdresse(), c.getTelephone(), c.getLienGoogleMaps(), c.getOrdre());
    }

    private ChiffreCleVitrine toEntity(ChiffreCleVitrineDto dto) {
        return ChiffreCleVitrine.builder().id(dto.id()).libelle(dto.libelle()).valeur(dto.valeur())
                .suffixe(dto.suffixe()).icone(dto.icone()).ordre(dto.ordre()).build();
    }

    private ChiffreCleVitrineDto toDto(ChiffreCleVitrine c) {
        return new ChiffreCleVitrineDto(c.getId(), c.getLibelle(), c.getValeur(), c.getSuffixe(), c.getIcone(), c.getOrdre());
    }

    private MembreEquipeVitrine toEntity(MembreEquipeVitrineDto dto) {
        return MembreEquipeVitrine.builder().id(dto.id()).nom(dto.nom()).fonction(dto.fonction())
                .photo(dto.photo()).ordre(dto.ordre()).build();
    }

    private MembreEquipeVitrineDto toDto(MembreEquipeVitrine m) {
        return new MembreEquipeVitrineDto(m.getId(), m.getNom(), m.getFonction(), m.getPhoto(), m.getOrdre());
    }

    private TemoignageVitrine toEntity(TemoignageVitrineDto dto) {
        return TemoignageVitrine.builder().id(dto.id()).nom(dto.nom()).promotion(dto.promotion())
                .citation(dto.citation()).photo(dto.photo()).ordre(dto.ordre()).build();
    }

    private TemoignageVitrineDto toDto(TemoignageVitrine t) {
        return new TemoignageVitrineDto(t.getId(), t.getNom(), t.getPromotion(), t.getCitation(), t.getPhoto(), t.getOrdre());
    }

    private PartenaireVitrine toEntity(PartenaireVitrineDto dto) {
        return PartenaireVitrine.builder().id(dto.id()).nom(dto.nom()).logo(dto.logo())
                .lienSiteWeb(dto.lienSiteWeb()).ordre(dto.ordre()).build();
    }

    private PartenaireVitrineDto toDto(PartenaireVitrine p) {
        return new PartenaireVitrineDto(p.getId(), p.getNom(), p.getLogo(), p.getLienSiteWeb(), p.getOrdre());
    }
}
