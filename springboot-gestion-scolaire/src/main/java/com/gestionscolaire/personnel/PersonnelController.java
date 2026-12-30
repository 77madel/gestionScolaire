package com.gestionscolaire.personnel;

import com.gestionscolaire.dto.PersonnelDtos.*;
import com.gestionscolaire.util.FichierUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Contrats, pièces, heures et absences des enseignants, du côté de l'école. */
@RestController
@RequestMapping("/api/personnel")
@RequiredArgsConstructor
public class PersonnelController {

    private static final MediaType EXCEL = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ContratsPersonnel contrats;
    private final HeuresPersonnel heures;
    private final EtatHeures etat;
    private final AbsencesPersonnel absences;

    // --- Contrats et pièces ---

    @GetMapping("/dossiers/{enseignant}")
    public DossierPersonnelDto dossier(@PathVariable UUID enseignant) {
        return contrats.dossier(enseignant);
    }

    @GetMapping("/dossiers/echeances")
    public List<EcheancePersonnelDto> echeances() {
        return contrats.echeances();
    }

    @PostMapping("/dossiers/{enseignant}/contrats")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID ajouterContrat(@PathVariable UUID enseignant, @Valid @RequestBody ContratSaisiDto dto) {
        return contrats.ajouter(enseignant, dto);
    }

    @PutMapping("/dossiers/contrats/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void modifierContrat(@PathVariable UUID id, @Valid @RequestBody ContratSaisiDto dto) {
        contrats.modifier(id, dto);
    }

    @PostMapping(value = "/dossiers/contrats/{id}/fichier", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void joindreAuContrat(@PathVariable UUID id, @RequestParam MultipartFile fichier) {
        contrats.joindreAuContrat(id, fichier);
    }

    @DeleteMapping("/dossiers/contrats/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerContrat(@PathVariable UUID id) {
        contrats.supprimerContrat(id);
    }

    @PostMapping("/dossiers/{enseignant}/pieces")
    @ResponseStatus(HttpStatus.CREATED)
    public UUID ajouterPiece(@PathVariable UUID enseignant, @Valid @RequestBody PieceSaisieDto dto) {
        return contrats.ajouter(enseignant, dto);
    }

    @PutMapping("/dossiers/pieces/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void modifierPiece(@PathVariable UUID id, @Valid @RequestBody PieceSaisieDto dto) {
        contrats.modifier(id, dto);
    }

    @PostMapping(value = "/dossiers/pieces/{id}/fichier", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void joindreALaPiece(@PathVariable UUID id, @RequestParam MultipartFile fichier) {
        contrats.joindreALaPiece(id, fichier);
    }

    @DeleteMapping("/dossiers/pieces/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerPiece(@PathVariable UUID id) {
        contrats.supprimerPiece(id);
    }

    @GetMapping("/dossiers/papiers/{id}")
    public ResponseEntity<byte[]> papier(@PathVariable UUID id) {
        return envoyer(contrats.papier(id, null));
    }

    static ResponseEntity<byte[]> envoyer(ContratsPersonnel.Papier p) {
        return ResponseEntity.ok().contentType(FichierUtil.typeMedia(p.chemin()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(p.nom(), StandardCharsets.UTF_8).build().toString()).body(p.contenu());
    }

    // --- Heures ---

    @GetMapping("/heures")
    public List<MoisEnseignantDto> heures(@RequestParam String mois) {
        return heures.duMois(mois);
    }

    @GetMapping("/heures/{enseignant}")
    public DetailHeuresDto detail(@PathVariable UUID enseignant, @RequestParam String mois) {
        return heures.detail(enseignant, mois);
    }

    @GetMapping("/heures/etat/pdf")
    public ResponseEntity<byte[]> etatPdf(@RequestParam String mois, @RequestParam boolean vacataires) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(etat.pdf(mois, vacataires));
    }

    @GetMapping("/heures/etat/excel")
    public ResponseEntity<byte[]> etatExcel(@RequestParam String mois, @RequestParam boolean vacataires) {
        return ResponseEntity.ok().contentType(EXCEL).body(etat.excel(mois, vacataires));
    }

    @PostMapping("/heures")
    @ResponseStatus(HttpStatus.CREATED)
    public void ajouter(@Valid @RequestBody HeureSaisieDto dto) {
        heures.ajouter(dto);
    }

    @PostMapping("/heures/relever")
    public List<MoisEnseignantDto> relever(@RequestParam String mois) {
        return heures.relever(mois);
    }

    @PostMapping("/heures/valider")
    public List<MoisEnseignantDto> valider(@Valid @RequestBody ValidationMoisDto dto) {
        return heures.valider(dto);
    }

    @PutMapping("/heures/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decider(@PathVariable UUID id, @Valid @RequestBody DecisionHeureDto dto) {
        heures.decider(id, dto);
    }

    // --- Absences ---

    @GetMapping("/absences")
    public List<AbsencePersonnelDto> absences(@RequestParam LocalDate du, @RequestParam LocalDate au) {
        return absences.entre(du, au);
    }

    @PostMapping("/absences")
    @ResponseStatus(HttpStatus.CREATED)
    public void noter(@Valid @RequestBody AbsencePersonnelSaisieDto dto) {
        absences.noter(dto);
    }

    @PutMapping("/absences/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void repondre(@PathVariable UUID id, @Valid @RequestBody ReponseAbsenceDto dto) {
        absences.repondre(id, dto);
    }

    @DeleteMapping("/absences/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id) {
        absences.supprimer(id, null);
    }
}
