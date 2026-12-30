package com.gestionscolaire.viescolaire;

import com.gestionscolaire.dto.VieScolaireDtos.*;
import com.gestionscolaire.service.EnseignantConnecte;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Cahier de textes, discipline, billets, manuels et signalements. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VieScolaireController {

    private static final MediaType EXCEL = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final CahierDeTextes cahier;
    private final Discipline discipline;
    private final Billets billets;
    private final Entrees entrees;
    private final Manuels manuels;
    private final Signalements signalements;
    private final ReglagesVieScolaire reglages;
    private final EnseignantConnecte moi;

    // --- Cahier de textes ---

    @GetMapping("/mon-cahier")
    public List<CoursCahierDto> miens(@RequestParam LocalDate du, @RequestParam LocalDate au) {
        return cahier.miens(moi.fiche(), du, au);
    }

    @PutMapping("/mon-cahier")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ecrire(@Valid @RequestBody LeconSaisieDto dto) {
        cahier.ecrire(moi.fiche(), dto);
    }

    @DeleteMapping("/mon-cahier/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void effacer(@PathVariable UUID id) {
        cahier.effacer(moi.fiche(), id);
    }

    @GetMapping("/cahier-de-textes")
    public List<LeconDto> deLaClasse(@RequestParam UUID classeId, @RequestParam LocalDate du, @RequestParam LocalDate au) {
        return cahier.deLaClasse(classeId, du, au);
    }

    @GetMapping("/cahier-de-textes/suivi")
    public List<SuiviCahierDto> suivi() {
        return cahier.suivi();
    }

    @GetMapping("/cahier-de-textes/progression")
    public List<ProgressionDto> progression(@RequestParam UUID niveauId, @RequestParam UUID matiereId) {
        return cahier.progression(niveauId, matiereId);
    }

    @PutMapping("/cahier-de-textes/progression")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void regler(@Valid @RequestBody ProgressionSaisieDto dto) {
        cahier.regler(dto);
    }

    @GetMapping("/espace-eleve/cahier-de-textes/{eleveId}")
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public List<LeconDto> pourLaFamille(@PathVariable UUID eleveId) {
        return cahier.pourEleve(eleveId);
    }

    // --- Discipline ---

    @GetMapping("/incidents-discipline")
    public List<FaitDto> faits(@RequestParam LocalDate du, @RequestParam LocalDate au) {
        return discipline.entre(du, au);
    }

    @GetMapping("/incidents-discipline/eleve/{eleveId}")
    @PreAuthorize("@roles.un('ADMINISTRATEUR','SECRETARIAT','RESPONSABLE_PEDAGOGIQUE') or (hasRole('ENSEIGNANT') and @securityService.enseignantAffecteAEleve(#eleveId))")
    public List<FaitDto> faitsDeLEleve(@PathVariable UUID eleveId) {
        return discipline.deLEleve(eleveId);
    }

    @PostMapping("/incidents-discipline")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID noter(@Valid @RequestBody FaitSaisiDto dto) {
        return discipline.noter(dto);
    }

    @PostMapping("/incidents-discipline/{id}/examiner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void examiner(@PathVariable UUID id, @Valid @RequestBody SuiteFaitDto dto) {
        discipline.examiner(id, dto);
    }

    @DeleteMapping("/incidents-discipline/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerFait(@PathVariable UUID id) {
        discipline.supprimer(id);
    }

    @PostMapping("/incidents-discipline/{id}/sanctions")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID sanctionner(@PathVariable UUID id, @Valid @RequestBody SanctionSaisieDto dto) {
        return discipline.sanctionner(id, dto);
    }

    @PostMapping("/incidents-discipline/sanctions/{id}/repondre")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void repondre(@PathVariable UUID id, @Valid @RequestBody AvisSanctionDto dto) {
        discipline.repondre(id, dto);
    }

    @DeleteMapping("/incidents-discipline/sanctions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(@PathVariable UUID id) {
        discipline.retirer(id);
    }

    @GetMapping("/incidents-discipline/conseil")
    public List<ConseilDisciplineDto> conseil() {
        return discipline.conseil();
    }

    @GetMapping("/incidents-discipline/conseil/excel")
    public ResponseEntity<byte[]> conseilExcel() {
        return ResponseEntity.ok().contentType(EXCEL).body(discipline.conseilExcel());
    }

    // --- Billets ---

    @GetMapping("/billets")
    public List<BilletDto> billets(@RequestParam LocalDate jour) {
        return billets.duJour(jour);
    }

    @PostMapping("/billets")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID remettre(@Valid @RequestBody BilletSaisiDto dto) {
        return billets.remettre(dto);
    }

    @GetMapping("/billets/{id}/pdf")
    public ResponseEntity<byte[]> billet(@PathVariable UUID id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(billets.pdf(id));
    }

    // --- Entrées ---

    @GetMapping("/entrees")
    public EntreesDto entrees(@RequestParam LocalDate jour) {
        return entrees.duJour(jour);
    }

    @PostMapping("/entrees")
    public EntreeLueDto entrer(@Valid @RequestBody CarteLueDto dto) {
        return entrees.lireCarte(dto.code());
    }

    /** Carte oubliée. */
    @PostMapping("/entrees/{eleveId}")
    public EntreeLueDto entrerSansCarte(@PathVariable UUID eleveId) {
        return entrees.sansCarte(eleveId);
    }

    @DeleteMapping("/entrees/{eleveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annulerEntree(@PathVariable UUID eleveId) {
        entrees.annuler(eleveId);
    }

    // --- Manuels ---

    @GetMapping("/manuels")
    public List<PretManuelDto> manuels() {
        return manuels.enCours();
    }

    @GetMapping("/manuels/classes/{classeId}")
    public List<PersonneDto> classe(@PathVariable UUID classeId) {
        return manuels.classe(classeId);
    }

    @PostMapping("/manuels")
    @ResponseStatus(HttpStatus.CREATED)
    public void preter(@Valid @RequestBody PretSaisiDto dto) {
        manuels.preter(dto);
    }

    @PostMapping("/manuels/retours")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rendre(@Valid @RequestBody RetourManuelsDto dto) {
        manuels.rendre(dto);
    }

    @DeleteMapping("/manuels/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void effacerPret(@PathVariable UUID id) {
        manuels.effacer(id);
    }

    // --- Signalements : ouverts à tous les comptes, lus par une seule personne ---

    @GetMapping("/signalements")
    public AccueilSignalementDto signalements() {
        return signalements.accueil();
    }

    @PostMapping("/signalements")
    @ResponseStatus(HttpStatus.CREATED)
    public void signaler(@Valid @RequestBody SignalementSaisiDto dto) {
        signalements.envoyer(dto);
    }

    @GetMapping("/signalements/recus")
    public List<SignalementDto> recus() {
        return signalements.recus();
    }

    @PutMapping("/signalements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suivre(@PathVariable UUID id, @Valid @RequestBody SuiviSignalementDto dto) {
        signalements.suivre(id, dto);
    }

    // --- Réglages et familles ---

    @GetMapping("/reglage-vie-scolaire")
    public ReglageVieScolaireDto reglage() {
        return reglages.lire();
    }

    @PutMapping("/reglage-vie-scolaire")
    public ReglageVieScolaireDto regler(@Valid @RequestBody ReglageVieScolaireDto dto) {
        return reglages.modifier(dto);
    }

    @GetMapping("/espace-eleve/vie-scolaire/{eleveId}")
    @PreAuthorize("@securityService.isSelfOrChild(#eleveId, authentication)")
    public VieScolaireFamilleDto vieScolaire(@PathVariable UUID eleveId) {
        return new VieScolaireFamilleDto(discipline.pourLaFamille(eleveId), billets.deLEleve(eleveId), manuels.deLEleve(eleveId));
    }
}
