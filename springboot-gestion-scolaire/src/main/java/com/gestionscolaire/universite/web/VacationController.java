package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.EtapeHeure;
import com.gestionscolaire.universite.model.TypePieceEnseignant;
import com.gestionscolaire.universite.service.ContratService;
import com.gestionscolaire.universite.service.DossierEnseignantService;
import com.gestionscolaire.universite.service.EtatVacationService;
import com.gestionscolaire.universite.service.HeureService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.ReglageVacationService;
import com.gestionscolaire.universite.web.VacationDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Enseignants de l'université : dossiers, service, contrats, contrôle des heures et états de vacation (EF-ENS-01 à 08). */
@RestController
@RequestMapping("/api/universite/vacations")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class VacationController {

    private final DossierEnseignantService dossiers;
    private final ContratService contrats;
    private final HeureService heures;
    private final EtatVacationService etats;
    private final ReglageVacationService reglages;

    // --- Enseignants ---

    @GetMapping("/enseignants")
    public List<EnseignantServiceDto> enseignants(@RequestParam UUID annee) {
        return dossiers.lister(annee);
    }

    @GetMapping("/enseignants/{id}")
    public FicheEnseignantDto fiche(@PathVariable UUID id, @RequestParam UUID annee) {
        return dossiers.fiche(id, annee);
    }

    @GetMapping("/enseignants/{id}/service")
    public ResponseEntity<byte[]> service(@PathVariable UUID id, @RequestParam UUID annee) {
        return pdf(dossiers.document(id, annee));
    }

    @GetMapping("/enseignants/{id}/heures")
    public ResponseEntity<byte[]> etatDesHeures(@PathVariable UUID id, @RequestParam UUID annee) {
        return pdf(heures.document(id, annee));
    }

    @PutMapping("/enseignants/{id}/dossier")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enregistrer(@PathVariable UUID id, @Valid @RequestBody DossierDto dto) {
        dossiers.enregistrer(id, dto);
    }

    @PostMapping("/enseignants/{id}/pieces")
    @ResponseStatus(HttpStatus.CREATED)
    public void deposer(@PathVariable UUID id, @RequestParam TypePieceEnseignant type, @RequestParam MultipartFile fichier) {
        dossiers.deposer(id, type, fichier);
    }

    @GetMapping("/pieces/{id}")
    public ResponseEntity<byte[]> piece(@PathVariable UUID id) {
        return PresenceController.reponse(dossiers.fichier(id));
    }

    @DeleteMapping("/pieces/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerPiece(@PathVariable UUID id) {
        dossiers.retirer(id);
    }

    // --- Contrats ---

    @PostMapping("/enseignants/{id}/contrats")
    @ResponseStatus(HttpStatus.CREATED)
    public void creerContrat(@PathVariable UUID id, @Valid @RequestBody ContratSaisieDto dto) {
        contrats.creer(id, dto);
    }

    @GetMapping("/contrats/{id}/document")
    public ResponseEntity<byte[]> contrat(@PathVariable UUID id) {
        return pdf(contrats.document(id));
    }

    @GetMapping("/contrats/{id}/signe")
    public ResponseEntity<byte[]> contratSigne(@PathVariable UUID id) {
        return PresenceController.reponse(contrats.signe(id));
    }

    @PostMapping("/contrats/{id}/signe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signer(@PathVariable UUID id, @RequestParam MultipartFile fichier) {
        contrats.signer(id, fichier);
    }

    @PostMapping("/contrats/{id}/arreter")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void arreter(@PathVariable UUID id, @Valid @RequestBody ArretContratDto dto) {
        contrats.arreter(id, dto);
    }

    @DeleteMapping("/contrats/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerContrat(@PathVariable UUID id) {
        contrats.supprimer(id);
    }

    // --- Contrôle des heures ---

    @GetMapping("/heures")
    public HeuresDto heures(@RequestParam UUID annee, @RequestParam(required = false) EtapeHeure etape, @RequestParam(required = false) UUID enseignant) {
        return heures.lister(annee, etape, enseignant);
    }

    @PostMapping("/heures/valider")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void valider(@RequestParam UUID annee, @Valid @RequestBody SelectionHeuresDto dto) {
        heures.valider(annee, dto.seances());
    }

    @PostMapping("/heures/approuver")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approuver(@RequestParam UUID annee, @Valid @RequestBody SelectionHeuresDto dto) {
        heures.approuver(annee, dto.seances());
    }

    @PostMapping("/heures/renvoyer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void renvoyer(@RequestParam UUID annee, @Valid @RequestBody RenvoiHeuresDto dto) {
        heures.renvoyer(annee, dto.seances(), dto.motif());
    }

    // --- États de vacation ---

    @GetMapping("/etats")
    public List<EtatVacationDto> etats(@RequestParam UUID annee) {
        return etats.lister(annee);
    }

    @GetMapping("/etats/a-payer")
    public List<ApercuEtatDto> aPayer(@RequestParam UUID annee, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jusquAu) {
        return etats.aPayer(annee, jusquAu);
    }

    @PostMapping("/etats")
    @ResponseStatus(HttpStatus.CREATED)
    public EtatDetailDto creerEtat(@Valid @RequestBody EtatSaisieDto dto) {
        return etats.creer(dto);
    }

    @GetMapping("/etats/classeur")
    public ResponseEntity<byte[]> classeur(@RequestParam UUID annee) {
        PlanningService.Document classeur = etats.classeur(annee);
        return Telechargement.reponse(classeur.nom(), Telechargement.EXCEL, classeur.contenu());
    }

    @GetMapping("/etats/{id}")
    public EtatDetailDto etat(@PathVariable UUID id) {
        return etats.detail(id);
    }

    @GetMapping("/etats/{id}/document")
    public ResponseEntity<byte[]> documentEtat(@PathVariable UUID id) {
        return pdf(etats.document(id));
    }

    @PostMapping("/etats/{id}/payer")
    public EtatDetailDto payer(@PathVariable UUID id, @Valid @RequestBody PaiementEtatDto dto) {
        return etats.payer(id, dto);
    }

    @PostMapping("/etats/{id}/annuler")
    public EtatDetailDto annuler(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return etats.annuler(id, dto.motif());
    }

    // --- Réglage ---

    @GetMapping("/reglage")
    public ReglageVacationDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/reglage")
    public ReglageVacationDto regler(@Valid @RequestBody ReglageVacationDto dto) {
        return reglages.regler(dto);
    }

    @GetMapping("/taux")
    public List<TauxDto> taux() {
        return reglages.taux();
    }

    @PostMapping("/taux")
    @ResponseStatus(HttpStatus.CREATED)
    public List<TauxDto> ajouterTaux(@Valid @RequestBody TauxDto dto) {
        return reglages.ajouterTaux(dto);
    }

    @DeleteMapping("/taux/{id}")
    public List<TauxDto> retirerTaux(@PathVariable UUID id) {
        return reglages.retirerTaux(id);
    }

    static ResponseEntity<byte[]> pdf(PlanningService.Document document) {
        return PlanningController.reponse(document, false);
    }
}
