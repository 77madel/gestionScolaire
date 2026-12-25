package com.gestionscolaire.controller;

import com.gestionscolaire.dto.AtoutVitrineDto;
import com.gestionscolaire.dto.CampusDto;
import com.gestionscolaire.dto.ChiffreCleVitrineDto;
import com.gestionscolaire.dto.FormationVitrineDto;
import com.gestionscolaire.model.EmplacementImageVitrine;
import com.gestionscolaire.repository.AtoutVitrineRepository;
import com.gestionscolaire.repository.FormationVitrineRepository;
import com.gestionscolaire.repository.PhotoAccueilVitrineRepository;
import com.gestionscolaire.dto.PhotoAccueilVitrineDto;
import com.gestionscolaire.dto.MembreEquipeVitrineDto;
import com.gestionscolaire.dto.PartenaireVitrineDto;
import com.gestionscolaire.dto.TemoignageVitrineDto;
import com.gestionscolaire.dto.VitrinePubliqueDto;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.repository.CampusRepository;
import com.gestionscolaire.repository.ChiffreCleVitrineRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.FiliereRepository;
import com.gestionscolaire.repository.MembreEquipeVitrineRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.PartenaireVitrineRepository;
import com.gestionscolaire.repository.TemoignageVitrineRepository;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Lecture publique agrégée du site vitrine (sans authentification, cf. SecurityConfig
 * /api/public/vitrine/** permitAll) - destinée au futur front Angular public. Lecture directe par
 * id d'établissement (sans TenantContext, puisque la requête n'est rattachée à aucun compte) :
 * même esprit que JournalAuditRepository.rechercherPourPlateforme. N'expose jamais de données
 * métier (élèves, notes, paiements).
 */
@RestController
@RequestMapping("/api/public/vitrine")
@RequiredArgsConstructor
public class VitrinePubliqueController {

    private final EtablissementRepository etablissementRepository;
    private final CampusRepository campusRepository;
    private final ChiffreCleVitrineRepository chiffreCleVitrineRepository;
    private final MembreEquipeVitrineRepository membreEquipeVitrineRepository;
    private final TemoignageVitrineRepository temoignageVitrineRepository;
    private final PartenaireVitrineRepository partenaireVitrineRepository;
    private final NiveauRepository niveauRepository;
    private final FiliereRepository filiereRepository;
    private final StorageService storageService;
    private final FormationVitrineRepository formationVitrineRepository;
    private final AtoutVitrineRepository atoutVitrineRepository;
    private final PhotoAccueilVitrineRepository photoAccueilVitrineRepository;

    /**
     * L'identifiant est soit le nom de l'établissement "slugifié" (ex. "intec-sup", forme affichée
     * aux visiteurs - cf. slugifier() et son équivalent frontend dans vitrine-config.component.ts),
     * soit son UUID (anciens liens).
     */
    @GetMapping("/{identifiant}")
    public ResponseEntity<VitrinePubliqueDto> get(@PathVariable String identifiant) {
        Etablissement etablissement = trouver(identifiant);
        if (etablissement == null || !etablissement.isVitrineActive()) {
            return ResponseEntity.notFound().build();
        }
        UUID etablissementId = etablissement.getId();

        VitrinePubliqueDto dto = new VitrinePubliqueDto(
                etablissement.getId(),
                etablissement.getNom(),
                etablissement.getLogo(),
                etablissement.getAdresse(),
                etablissement.getTelephone(),
                etablissement.getEmail(),
                etablissement.getVitrineSlogan(),
                etablissement.getVitrineHoraires(),
                etablissement.getVitrineFacebook(),
                etablissement.getVitrineLinkedin(),
                etablissement.getVitrineX(),
                etablissement.getVitrineInstagram(),
                etablissement.getVitrineWhatsapp(),
                campusRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(c -> new CampusDto(c.getId(), c.getNom(), c.getAdresse(), c.getTelephone(), c.getLienGoogleMaps(), c.getOrdre()))
                        .toList(),
                chiffreCleVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(c -> new ChiffreCleVitrineDto(c.getId(), c.getLibelle(), c.getValeur(), c.getSuffixe(), c.getIcone(), c.getOrdre()))
                        .toList(),
                membreEquipeVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(m -> new MembreEquipeVitrineDto(m.getId(), m.getNom(), m.getFonction(), m.getPhoto(), m.getOrdre()))
                        .toList(),
                temoignageVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(t -> new TemoignageVitrineDto(t.getId(), t.getNom(), t.getPromotion(), t.getCitation(), t.getPhoto(), t.getOrdre()))
                        .toList(),
                partenaireVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(p -> new PartenaireVitrineDto(p.getId(), p.getNom(), p.getLogo(), p.getLienSiteWeb(), p.getOrdre()))
                        .toList(),
                niveauRepository.findByEtablissementId(etablissementId).stream()
                        .sorted(Comparator.comparing(Niveau::getOrdre))
                        .map(Niveau::getLibelle)
                        .toList(),
                filiereRepository.findByEtablissementId(etablissementId).stream()
                        .map(com.gestionscolaire.model.Filiere::getLibelle)
                        .toList(),
                etablissement.getVitrineHeroTitre(),
                etablissement.getVitrineHeroAccroche(),
                etablissement.getVitrineAPropos(),
                etablissement.getVitrineCouleurPrimaire(),
                etablissement.getVitrineCouleurAccent(),
                etablissement.getVitrineImageHero(),
                etablissement.getVitrineImageAPropos1(),
                etablissement.getVitrineImageAPropos2(),
                etablissement.getVitrineImageCta(),
                formationVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(f -> new FormationVitrineDto(f.getId(), f.getTitre(), f.getDescription(), f.getOrdre()))
                        .toList(),
                atoutVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(a -> new AtoutVitrineDto(a.getId(), a.getTitre(), a.getDescription(), a.getOrdre()))
                        .toList(),
                photoAccueilVitrineRepository.findByEtablissementIdOrderByOrdreAsc(etablissementId).stream()
                        .map(p -> new PhotoAccueilVitrineDto(p.getId(), p.getChemin(), p.getOrdre()))
                        .toList()
        );
        return ResponseEntity.ok(dto);
    }

    // --- Images : jamais sensibles (contenu marketing destiné à être public), donc servies sans
    // authentification ici plutôt que via le mécanisme JWT+blob utilisé pour les photos d'élèves -
    // réutilisable aussi bien par l'aperçu de l'écran de gestion que par le futur front public. ---

    @GetMapping("/{etablissementId}/logo")
    public ResponseEntity<byte[]> logoEtablissement(@PathVariable UUID etablissementId) {
        return etablissementRepository.findById(etablissementId)
                .map(e -> servirImage(e.getLogo()))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{etablissementId}/images/{emplacement}")
    public ResponseEntity<byte[]> imageSite(@PathVariable UUID etablissementId, @PathVariable String emplacement) {
        EmplacementImageVitrine e = EmplacementImageVitrine.depuisCode(emplacement);
        if (e == null) return ResponseEntity.notFound().build();
        return etablissementRepository.findById(etablissementId)
                .filter(Etablissement::isVitrineActive)
                .map(etab -> servirImage(e.lire(etab)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/photos-accueil/{id}")
    public ResponseEntity<byte[]> photoAccueil(@PathVariable UUID id) {
        return photoAccueilVitrineRepository.findById(id)
                .map(p -> servirImage(p.getChemin()))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/equipe/{id}/photo")
    public ResponseEntity<byte[]> photoMembreEquipe(@PathVariable UUID id) {
        return membreEquipeVitrineRepository.findById(id)
                .map(m -> servirImage(m.getPhoto()))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/temoignages/{id}/photo")
    public ResponseEntity<byte[]> photoTemoignage(@PathVariable UUID id) {
        return temoignageVitrineRepository.findById(id)
                .map(t -> servirImage(t.getPhoto()))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/partenaires/{id}/logo")
    public ResponseEntity<byte[]> logoPartenaire(@PathVariable UUID id) {
        return partenaireVitrineRepository.findById(id)
                .map(p -> servirImage(p.getLogo()))
                .orElse(ResponseEntity.notFound().build());
    }

    private Etablissement trouver(String identifiant) {
        try {
            return etablissementRepository.findById(UUID.fromString(identifiant)).orElse(null);
        } catch (IllegalArgumentException pasUnUuid) {
            String slug = slugifier(identifiant);
            // Seuls les établissements à vitrine active sont candidats : un homonyme désactivé ne
            // masque pas celui qui l'est. En cas d'homonymes actifs, on ne devine pas (404).
            List<Etablissement> correspondants = etablissementRepository.findAll().stream()
                    .filter(Etablissement::isVitrineActive)
                    .filter(e -> slugifier(e.getNom()).equals(slug))
                    .toList();
            return correspondants.size() == 1 ? correspondants.get(0) : null;
        }
    }

    /** "Intec Sup Côte d'Ivoire" -> "intec-sup-cote-d-ivoire" (accents retirés, minuscules, tirets). */
    public static String slugifier(String texte) {
        if (texte == null) return "";
        String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
    }

    private ResponseEntity<byte[]> servirImage(String cheminRelatif) {
        if (cheminRelatif == null || cheminRelatif.isBlank()) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(cheminRelatif);
        String chemin = cheminRelatif.toLowerCase();
        MediaType type = chemin.endsWith(".png") ? MediaType.IMAGE_PNG
                : chemin.endsWith(".webp") ? MediaType.parseMediaType("image/webp")
                : MediaType.IMAGE_JPEG;
        // Le nom de fichier change à chaque nouvelle photo (cf. VitrineServiceImpl.uploaderImage) :
        // une mise en cache longue côté navigateur est donc sans risque pour les photos du site.
        return ResponseEntity.ok().contentType(type)
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofHours(1)).cachePublic())
                .body(contenu);
    }
}
