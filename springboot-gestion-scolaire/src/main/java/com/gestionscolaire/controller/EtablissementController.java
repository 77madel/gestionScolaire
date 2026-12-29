package com.gestionscolaire.controller;

import com.gestionscolaire.dto.ChangementProfilDto;
import com.gestionscolaire.dto.EtablissementAnnuaireDto;
import com.gestionscolaire.dto.EtablissementCreationDto;
import com.gestionscolaire.dto.EtablissementDto;
import com.gestionscolaire.dto.EtablissementResumeDto;
import com.gestionscolaire.dto.ProfilEtablissementDto;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.EtablissementService;
import com.gestionscolaire.storage.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/etablissement")
@RequiredArgsConstructor
public class EtablissementController {

    private final EtablissementService etablissementService;
    private final ReglesCycleResolver reglesCycleResolver;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final StorageService storageService;
    private final com.gestionscolaire.service.EleveService eleveService;
    private final com.gestionscolaire.service.CompatibiliteTransfert compatibiliteTransfert;

    /**
     * Vue plateforme (rôle SUPER_ADMIN, cf. SecurityConfig) : tous les établissements, pour
     * piloter leur inscription/activation - un administrateur d'établissement n'y a pas accès.
     */
    @GetMapping("/tous")
    public List<EtablissementResumeDto> findAll() {
        return etablissementService.findAll().stream()
                .map(e -> new EtablissementResumeDto(
                        e.getId(),
                        e.getNom(),
                        e.getProfil(),
                        e.isStatutActif(),
                        e.getDateCreation(),
                        utilisateurRepository.countByEtablissementIdAndRoleNot(e.getId(), Role.SUPER_ADMIN)))
                .toList();
    }

    /**
     * Annuaire minimal (id + nom) des autres établissements actifs, pour choisir une destination
     * de transfert - cf. DemandeTransfertEleveController. Accessible à tout ADMINISTRATEUR
     * (contrairement à /tous, réservé SUPER_ADMIN) : aucune donnée sensible exposée ici.
     */
    /**
     * Annuaire des autres établissements actifs. Avec eleveId : seulement ceux qui accueillent le
     * cycle de cet élève, pour choisir une destination de transfert (S2, étape 6).
     */
    @GetMapping("/annuaire")
    public List<EtablissementAnnuaireDto> annuaire(@RequestParam(required = false) UUID eleveId) {
        java.util.function.Predicate<com.gestionscolaire.model.Etablissement> accueille = e -> true;
        if (eleveId != null) {
            com.gestionscolaire.model.Eleve eleve = eleveService.findById(eleveId);
            accueille = e -> compatibiliteTransfert.accepte(e, eleve);
        }
        return etablissementService.findAutresActifs().stream()
                .filter(accueille)
                .map(e -> new EtablissementAnnuaireDto(e.getId(), e.getNom()))
                .toList();
    }

    /** Bloque la connexion de tous les comptes de cet établissement (réservé SUPER_ADMIN). */
    @PostMapping("/{id}/desactiver")
    public ResponseEntity<Void> desactiver(@PathVariable UUID id) {
        etablissementService.desactiver(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/activer")
    public ResponseEntity<Void> activer(@PathVariable UUID id) {
        etablissementService.activer(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<EtablissementDto> getConfiguration() {
        return ResponseEntity.ok(toDto(etablissementService.getConfiguration()));
    }

    @PostMapping
    public ResponseEntity<EtablissementDto> create(@Valid @RequestBody EtablissementDto dto) {
        Etablissement cree = etablissementService.create(toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    /**
     * Crée un nouvel établissement et son premier compte administrateur (opération interne,
     * réservée au rôle plateforme SUPER_ADMIN - cf. SecurityConfig). Pas d'inscription publique.
     */
    @PostMapping("/creer-avec-admin")
    public ResponseEntity<EtablissementDto> creerAvecAdmin(@Valid @RequestBody EtablissementCreationDto dto) {
        Etablissement aCreer = toEntity(dto.etablissement());
        aCreer.setProfil(dto.profil());
        Etablissement cree = etablissementService.creerAvecPremierAdmin(aCreer, dto.premierAdmin());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(cree));
    }

    /** Profil de l'établissement de la requête et cycles autorisés (tout rôle d'établissement). */
    @GetMapping("/profil")
    public ProfilEtablissementDto profil() {
        Etablissement configuration = etablissementService.getConfiguration();
        return versDto(configuration);
    }

    /** Change le profil (SUPER_ADMIN) - refusé dès qu'une inscription existe, cf. EtablissementService.changerProfil. */
    @PutMapping("/{id}/profil")
    public ProfilEtablissementDto changerProfil(@PathVariable UUID id, @Valid @RequestBody ChangementProfilDto dto) {
        Etablissement modifie = etablissementService.changerProfil(id, dto.profil());
        return versDto(modifie);
    }

    private ProfilEtablissementDto versDto(Etablissement etablissement) {
        ProfilEtablissement profil = etablissement.getProfil();
        return new ProfilEtablissementDto(profil, profil.cyclesAutorises(), profil.modulesActifs(),
                reglesCycleResolver.libellesDe(profil).enCarte(), etablissement.getDelaiInactiviteMinutes(), etablissement.getId());
    }

    /**
     * Détail d'un établissement pour l'écran plateforme "Modifier l'établissement" (SUPER_ADMIN,
     * cf. SecurityConfig) : le SUPER_ADMIN n'a pas d'établissement de rattachement, il ne peut donc
     * pas passer par GET /api/etablissement (configuration de l'établissement de la requête).
     */
    @GetMapping("/plateforme/{id}")
    public EtablissementDto findPourPlateforme(@PathVariable UUID id) {
        return toDto(etablissementService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EtablissementDto> update(@PathVariable UUID id, @Valid @RequestBody EtablissementDto dto) {
        return ResponseEntity.ok(toDto(etablissementService.update(id, toEntity(dto))));
    }

    /** Écran "Site vitrine" - cf. SecurityConfig (ADMIN+SECRETARIAT, contrairement au PUT ci-dessus). */
    @PutMapping("/{id}/vitrine")
    public ResponseEntity<EtablissementDto> mettreAJourVitrine(@PathVariable UUID id,
            @RequestBody com.gestionscolaire.dto.VitrineConfigDto dto) {
        return ResponseEntity.ok(toDto(etablissementService.mettreAJourVitrine(id, dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        etablissementService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EtablissementDto uploaderLogo(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(etablissementService.uploaderLogo(id, fichier));
    }

    @GetMapping("/{id}/logo")
    public ResponseEntity<byte[]> telechargerLogo(@PathVariable UUID id) {
        Etablissement etablissement = etablissementService.findById(id);
        if (etablissement.getLogo() == null || etablissement.getLogo().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(etablissement.getLogo());
        MediaType type = etablissement.getLogo().toLowerCase().endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(contenu);
    }

    @PostMapping(value = "/{id}/maquette-bulletin", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EtablissementDto uploaderMaquetteBulletin(@PathVariable UUID id, @RequestParam("fichier") MultipartFile fichier) {
        return toDto(etablissementService.uploaderMaquetteBulletin(id, fichier));
    }

    @GetMapping("/{id}/maquette-bulletin")
    public ResponseEntity<byte[]> telechargerMaquetteBulletin(@PathVariable UUID id) {
        Etablissement etablissement = etablissementService.findById(id);
        if (etablissement.getBulletinMaquettePdf() == null || etablissement.getBulletinMaquettePdf().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        byte[] contenu = storageService.lire(etablissement.getBulletinMaquettePdf());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(contenu);
    }

    private Etablissement toEntity(EtablissementDto dto) {
        Etablissement e = new Etablissement();
        e.setId(dto.id());
        e.setNom(dto.nom());
        e.setLogo(dto.logo());
        e.setAdresse(dto.adresse());
        e.setTelephone(dto.telephone());
        e.setEmail(dto.email());
        e.setCachet(dto.cachet());
        if (dto.anneeScolaireActiveId() != null) {
            anneeScolaireRepository.findById(dto.anneeScolaireActiveId()).ifPresent(e::setAnneeScolaireActive);
        }
        e.setCarteCouleurPrimaire(valeurOuDefaut(dto.carteCouleurPrimaire(), "#0B2545"));
        e.setCarteCouleurSecondaire(valeurOuDefaut(dto.carteCouleurSecondaire(), "#C9A227"));
        e.setCarteTitre(valeurOuDefaut(dto.carteTitre(), "Carte officielle d'identité scolaire"));
        e.setCartePiedDePage(valeurOuDefaut(dto.cartePiedDePage(), "ASSIDUITÉ • RESPECT • DISCIPLINE • EXCELLENCE"));
        e.setCarteAfficherPhoto(dto.carteAfficherPhoto() != null ? dto.carteAfficherPhoto() : Boolean.TRUE);
        e.setCarteAfficherQrCode(dto.carteAfficherQrCode() != null ? dto.carteAfficherQrCode() : Boolean.TRUE);
        e.setSeuilPassage(dto.seuilPassage() != null ? dto.seuilPassage() : new java.math.BigDecimal("10.00"));
        e.setSeuilExamenConseil(dto.seuilExamenConseil() != null ? dto.seuilExamenConseil() : new BigDecimal("9.00"));
        e.setBulletinDecimalesMoyenne(dto.bulletinDecimalesMoyenne() != null ? dto.bulletinDecimalesMoyenne() : 2);
        e.setBulletinAfficherRang(dto.bulletinAfficherRang() != null ? dto.bulletinAfficherRang() : Boolean.TRUE);
        e.setBulletinAfficherAssiduite(dto.bulletinAfficherAssiduite() != null ? dto.bulletinAfficherAssiduite() : Boolean.TRUE);
        e.setBulletinSeuilFelicitations(dto.bulletinSeuilFelicitations());
        e.setBulletinSeuilEncouragements(dto.bulletinSeuilEncouragements());
        e.setBulletinSeuilAvertissement(dto.bulletinSeuilAvertissement());
        e.setBulletinCoefDevoir(dto.bulletinCoefDevoir() != null ? dto.bulletinCoefDevoir() : new BigDecimal("1.0"));
        e.setBulletinCoefExamen(dto.bulletinCoefExamen() != null ? dto.bulletinCoefExamen() : new BigDecimal("2.0"));
        e.setBulletinCoefClasseCycle1(dto.bulletinCoefClasseCycle1() != null ? dto.bulletinCoefClasseCycle1() : BigDecimal.ZERO);
        e.setBulletinCoefCompositionCycle1(dto.bulletinCoefCompositionCycle1() != null ? dto.bulletinCoefCompositionCycle1() : BigDecimal.ONE);
        e.setBulletinCoefConduite(dto.bulletinCoefConduite() != null ? dto.bulletinCoefConduite() : new BigDecimal("1.0"));
        e.setBulletinConduiteNoteBase(dto.bulletinConduiteNoteBase() != null ? dto.bulletinConduiteNoteBase() : new BigDecimal("18.00"));
        e.setBulletinConduitePenalite(dto.bulletinConduitePenalite() != null ? dto.bulletinConduitePenalite() : new BigDecimal("2.00"));
        e.setBulletinMaquettePdf(dto.bulletinMaquettePdf());
        e.setBulletinMaquettePositions(dto.bulletinMaquettePositions());
        e.setSeuilAlerteAbsencesNonJustifiees(dto.seuilAlerteAbsencesNonJustifiees() != null ? dto.seuilAlerteAbsencesNonJustifiees() : 3);
        e.setSeuilAlerteRetardsNonJustifies(dto.seuilAlerteRetardsNonJustifies() != null ? dto.seuilAlerteRetardsNonJustifies() : 3);
        // null : conservé (mise à jour) ou 3 par défaut (création), cf. EtablissementServiceImpl.
        e.setDelaiInactiviteMinutes(dto.delaiInactiviteMinutes());
        e.setLettreAvertissementModele(dto.lettreAvertissementModele());
        // Le contenu vitrine n'est jamais modifié depuis ce DTO "paramètres" (cf.
        // EtablissementServiceImpl.update, qui reporte les valeurs existantes) - vitrineActive est
        // initialisé à true ici uniquement pour que la création d'un nouvel établissement (create())
        // reparte avec une vitrine active par défaut, cohérent avec le défaut en base (V43).
        e.setVitrineActive(true);
        return e;
    }

    private String valeurOuDefaut(String valeur, String defaut) {
        return valeur != null && !valeur.isBlank() ? valeur : defaut;
    }

    private EtablissementDto toDto(Etablissement e) {
        return new EtablissementDto(e.getId(), e.getNom(), e.getLogo(), e.getAdresse(), e.getTelephone(),
                e.getEmail(), e.getCachet(),
                e.getAnneeScolaireActive() != null ? e.getAnneeScolaireActive().getId() : null,
                e.getCarteCouleurPrimaire(), e.getCarteCouleurSecondaire(), e.getCarteTitre(),
                e.getCartePiedDePage(), e.isCarteAfficherPhoto(), e.isCarteAfficherQrCode(), e.getSeuilPassage(), e.getSeuilExamenConseil(),
                e.getBulletinDecimalesMoyenne(), e.isBulletinAfficherRang(), e.isBulletinAfficherAssiduite(),
                e.getBulletinSeuilFelicitations(), e.getBulletinSeuilEncouragements(), e.getBulletinSeuilAvertissement(),
                e.getBulletinCoefDevoir(), e.getBulletinCoefExamen(),
                e.getBulletinCoefClasseCycle1(), e.getBulletinCoefCompositionCycle1(), e.getBulletinCoefConduite(),
                e.getBulletinConduiteNoteBase(), e.getBulletinConduitePenalite(),
                e.getBulletinMaquettePdf(), e.getBulletinMaquettePositions(),
                e.getSeuilAlerteAbsencesNonJustifiees(), e.getSeuilAlerteRetardsNonJustifies(), e.getDelaiInactiviteMinutes(),
                e.getLettreAvertissementModele(),
                e.getVitrineSlogan(), e.getVitrineHoraires(), e.getVitrineFacebook(), e.getVitrineLinkedin(),
                e.getVitrineX(), e.getVitrineInstagram(), e.getVitrineWhatsapp(), e.isVitrineActive(),
                e.getVitrineHeroTitre(), e.getVitrineHeroAccroche(), e.getVitrineAPropos(),
                e.getVitrineCouleurPrimaire(), e.getVitrineCouleurAccent(), e.getVitrineImageHero(),
                e.getVitrineImageAPropos1(), e.getVitrineImageAPropos2(), e.getVitrineImageCta());
    }
}
