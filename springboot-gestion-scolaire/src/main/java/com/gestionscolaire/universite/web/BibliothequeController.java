package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.EtatExemplaire;
import com.gestionscolaire.universite.model.GenreOuvrage;
import com.gestionscolaire.universite.model.ProfilLecteur;
import com.gestionscolaire.universite.service.CatalogueService;
import com.gestionscolaire.universite.service.PretService;
import com.gestionscolaire.universite.service.ReglageBibliothequeService;
import com.gestionscolaire.universite.service.ReservationService;
import com.gestionscolaire.universite.web.BibliothequeDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Bibliothèque : catalogue pour tous, guichet pour ceux qui la tiennent (EF-BIB). */
@RestController
@RequestMapping("/api/universite/bibliotheque")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class BibliothequeController {

    private final CatalogueService catalogue;
    private final PretService prets;
    private final ReservationService reservations;
    private final ReglageBibliothequeService reglages;

    // --- Pour tous ---

    @GetMapping("/catalogue")
    public CatalogueDto chercher(@RequestParam(required = false) String texte, @RequestParam(required = false) GenreOuvrage genre, @RequestParam(defaultValue = "false") boolean archives,
                                 @RequestParam(defaultValue = "0") int page) {
        return catalogue.chercher(texte, genre, archives, page);
    }

    @GetMapping("/catalogue/{id}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable UUID id) {
        return PresenceController.reponse(catalogue.fichier(id));
    }

    @GetMapping("/moi")
    public LecteurDto moi() {
        return prets.moi();
    }

    @PostMapping("/moi/prets/{id}/prolonger")
    public LecteurDto prolongerLeMien(@PathVariable UUID id) {
        return prets.prolongerLeMien(id);
    }

    @PostMapping("/moi/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public LecteurDto reserver(@Valid @RequestBody ReservationSaisieDto dto) {
        reservations.reserverPourMoi(dto.ouvrageId());
        return prets.moi();
    }

    @PostMapping("/moi/reservations/{id}/annuler")
    public LecteurDto annulerLaMienne(@PathVariable UUID id) {
        reservations.annulerLaMienne(id);
        return prets.moi();
    }

    // --- Catalogue, tenu par la bibliothèque ---

    @GetMapping("/ouvrages/{id}")
    public OuvrageDetailDto ouvrage(@PathVariable UUID id) {
        return catalogue.detail(id);
    }

    @PostMapping("/ouvrages")
    @ResponseStatus(HttpStatus.CREATED)
    public OuvrageDetailDto creer(@Valid @RequestBody OuvrageSaisieDto dto) {
        return catalogue.creer(dto);
    }

    @PutMapping("/ouvrages/{id}")
    public OuvrageDetailDto modifier(@PathVariable UUID id, @Valid @RequestBody OuvrageSaisieDto dto) {
        return catalogue.modifier(id, dto);
    }

    @PostMapping("/ouvrages/{id}/archivage")
    public OuvrageDetailDto archiver(@PathVariable UUID id, @RequestParam boolean archive) {
        return catalogue.archiver(id, archive);
    }

    @PostMapping("/ouvrages/{id}/fichier")
    public OuvrageDetailDto joindre(@PathVariable UUID id, @RequestParam MultipartFile fichier) {
        return catalogue.joindre(id, fichier);
    }

    @PostMapping("/ouvrages/{id}/accord")
    public OuvrageDetailDto changerAccord(@PathVariable UUID id, @Valid @RequestBody DiffusionDto dto) {
        return catalogue.changerAccord(id, dto);
    }

    @PostMapping("/ouvrages/{id}/exemplaires")
    @ResponseStatus(HttpStatus.CREATED)
    public OuvrageDetailDto ajouter(@PathVariable UUID id, @Valid @RequestBody AjoutExemplairesDto dto) {
        return catalogue.ajouter(id, dto);
    }

    @PostMapping("/exemplaires/{id}/etat")
    public OuvrageDetailDto changerEtat(@PathVariable UUID id, @RequestParam EtatExemplaire etat) {
        return catalogue.changerEtat(id, etat);
    }

    @GetMapping("/memoires")
    public List<MemoireACataloguerDto> memoires() {
        return catalogue.memoires();
    }

    @PostMapping("/memoires/{id}")
    @ResponseStatus(HttpStatus.CREATED)
    public OuvrageDetailDto cataloguer(@PathVariable UUID id, @Valid @RequestBody CatalogageMemoireDto dto) {
        return catalogue.cataloguer(id, dto);
    }

    // --- Guichet ---

    @GetMapping("/prets")
    public SuiviBibliothequeDto suivi() {
        return prets.suivi();
    }

    @PostMapping("/prets")
    @ResponseStatus(HttpStatus.CREATED)
    public LecteurDto preter(@Valid @RequestBody PretSaisieDto dto) {
        return prets.preter(dto);
    }

    @PostMapping("/retours")
    public RetourDto rendre(@Valid @RequestBody RetourSaisieDto dto) {
        return prets.rendre(dto.code());
    }

    @PostMapping("/prets/{id}/prolonger")
    public LecteurDto prolonger(@PathVariable UUID id) {
        return prets.prolonger(id);
    }

    @PostMapping("/prets/{id}/perdu")
    public LecteurDto noterPerdu(@PathVariable UUID id) {
        return prets.noterPerdu(id);
    }

    @PostMapping("/prets/{id}/reglement")
    public LecteurDto regler(@PathVariable UUID id, @Valid @RequestBody ReglementDto dto) {
        return prets.regler(id, dto.observation());
    }

    @PostMapping("/ouvrages/{id}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public OuvrageDetailDto reserverPour(@PathVariable UUID id, @Valid @RequestBody ReservationGuichetDto dto) {
        reservations.reserverPour(dto.matricule(), id);
        return catalogue.detail(id);
    }

    @PostMapping("/reservations/{id}/annuler")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annuler(@PathVariable UUID id) {
        reservations.annuler(id);
    }

    @GetMapping("/lecteurs")
    public List<LecteurCourtDto> rechercher(@RequestParam String texte) {
        return prets.rechercher(texte);
    }

    @GetMapping("/lecteurs/{profil}/{id}")
    public LecteurDto lecteur(@PathVariable ProfilLecteur profil, @PathVariable UUID id) {
        return prets.lecteur(profil, id);
    }

    @GetMapping("/lecteurs/{profil}/{id}/quitus")
    public ResponseEntity<byte[]> attestation(@PathVariable ProfilLecteur profil, @PathVariable UUID id) {
        return PlanningController.reponse(prets.attestation(profil, id), false);
    }

    @PostMapping("/lecteurs/ETUDIANT/{id}/quitus")
    public LecteurDto noterQuitus(@PathVariable UUID id, @RequestParam boolean donne) {
        return prets.noterQuitus(id, donne);
    }

    @GetMapping("/reglage")
    public ReglageBibliothequeDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/reglage")
    public ReglageBibliothequeDto regler(@Valid @RequestBody ReglageBibliothequeDto dto) {
        return reglages.regler(dto);
    }
}
