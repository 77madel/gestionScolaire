package com.gestionscolaire.universite.web;

import com.gestionscolaire.web.Telechargement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.service.AffectationCoursService;
import com.gestionscolaire.universite.service.PlanningService;
import com.gestionscolaire.universite.service.PropositionPlanning;
import com.gestionscolaire.universite.service.PlanningService.Document;
import com.gestionscolaire.universite.web.PlanningDtos.AffectationCoursSaisieDto;
import com.gestionscolaire.universite.web.PlanningDtos.ChargeEnseignantDto;
import com.gestionscolaire.universite.web.PlanningDtos.FaiteDto;
import com.gestionscolaire.universite.web.PlanningDtos.FiltrePlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.IndisponibiliteDto;
import com.gestionscolaire.universite.web.PlanningDtos.JourFerieDto;
import com.gestionscolaire.universite.web.PlanningDtos.PlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.PropositionDemandeDto;
import com.gestionscolaire.universite.web.PlanningDtos.PropositionDto;
import com.gestionscolaire.universite.web.PlanningDtos.PublicationDto;
import com.gestionscolaire.universite.web.PlanningDtos.PublicationResultatDto;
import com.gestionscolaire.universite.web.PlanningDtos.RattrapageDto;
import com.gestionscolaire.universite.web.PlanningDtos.RetraitDto;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceSaisieDto;
import com.gestionscolaire.universite.web.PlanningDtos.SemestrePlanningDto;
import com.gestionscolaire.universite.web.PlanningDtos.VerificationDto;
import com.gestionscolaire.universite.web.ScolariteDto.MotifDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Emploi du temps de l'université, affectations et contraintes. */
@RestController
@RequestMapping("/api/universite/planning")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class PlanningController {

    private final PlanningService planning;
    private final AffectationCoursService affectations;
    private final PropositionPlanning proposition;

    @GetMapping("/seances")
    public PlanningDto seances(@Valid FiltrePlanningDto filtre) {
        return planning.lister(filtre);
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@Valid FiltrePlanningDto filtre) {
        return reponse(planning.document(filtre, false), false);
    }

    @GetMapping("/calendrier")
    public ResponseEntity<byte[]> calendrier(@Valid FiltrePlanningDto filtre) {
        return reponse(planning.document(filtre, true), true);
    }

    @PostMapping("/seances/verifier")
    public VerificationDto verifier(@Valid @RequestBody SeanceSaisieDto dto, @RequestParam(required = false) UUID seance) {
        return planning.verifier(dto, seance);
    }

    @PostMapping("/seances")
    @ResponseStatus(HttpStatus.CREATED)
    public List<SeanceDto> creer(@Valid @RequestBody SeanceSaisieDto dto) {
        return planning.creer(dto);
    }

    @PutMapping("/seances/{id}")
    public List<SeanceDto> modifier(@PathVariable UUID id, @Valid @RequestBody SeanceSaisieDto dto,
                                    @RequestParam(defaultValue = "false") boolean suivantes) {
        return planning.modifier(id, dto, suivantes);
    }

    @PostMapping("/seances/{id}/retirer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(@PathVariable UUID id, @Valid @RequestBody RetraitDto dto) {
        planning.retirer(id, dto);
    }

    @PostMapping("/seances/{id}/reporter")
    public SeanceDto reporter(@PathVariable UUID id, @Valid @RequestBody MotifDto dto) {
        return planning.reporter(id, dto.motif());
    }

    @PostMapping("/seances/{id}/rattrapage")
    @ResponseStatus(HttpStatus.CREATED)
    public SeanceDto rattraper(@PathVariable UUID id, @Valid @RequestBody RattrapageDto dto) {
        return planning.rattraper(id, dto);
    }

    @PostMapping("/seances/{id}/faite")
    public SeanceDto declarer(@PathVariable UUID id, @Valid @RequestBody FaiteDto dto) {
        return planning.declarer(id, dto.faite());
    }

    @PostMapping("/publier")
    public PublicationResultatDto publier(@Valid @RequestBody PublicationDto dto) {
        return planning.publier(dto);
    }

    /** Place les heures qui restent, sans rien publier. */
    @PostMapping("/seances/proposition")
    public PropositionDto proposer(@Valid @RequestBody PropositionDemandeDto dto) {
        return proposition.proposer(dto);
    }

    @PostMapping("/seances/brouillons/effacer")
    public PublicationResultatDto effacerBrouillons(@Valid @RequestBody PublicationDto dto) {
        return new PublicationResultatDto(proposition.effacer(dto.anneeId(), dto.formationId(), dto.semestre()));
    }

    // --- Affectations et volumes ---

    @GetMapping("/semestre")
    public SemestrePlanningDto semestre(@RequestParam UUID annee, @RequestParam UUID formation, @RequestParam int semestre) {
        return affectations.semestre(annee, formation, semestre);
    }

    @PostMapping("/affectations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void affecter(@Valid @RequestBody AffectationCoursSaisieDto dto) {
        affectations.affecter(dto);
    }

    /** Charge de l'enseignant avant et après, sans rien enregistrer. */
    @PostMapping("/affectations/charge")
    public ChargeEnseignantDto charge(@Valid @RequestBody AffectationCoursSaisieDto dto) {
        return affectations.charge(dto);
    }

    @DeleteMapping("/affectations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerAffectation(@PathVariable UUID id) {
        affectations.retirer(id);
    }

    // --- Contraintes ---

    @GetMapping("/jours-feries")
    public List<JourFerieDto> joursFeries() {
        return affectations.joursFeries();
    }

    @PostMapping("/jours-feries")
    @ResponseStatus(HttpStatus.CREATED)
    public JourFerieDto ajouterJourFerie(@Valid @RequestBody JourFerieDto dto) {
        return affectations.ajouterJourFerie(dto);
    }

    @DeleteMapping("/jours-feries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerJourFerie(@PathVariable UUID id) {
        affectations.supprimerJourFerie(id);
    }

    @GetMapping("/indisponibilites")
    public List<IndisponibiliteDto> indisponibilites() {
        return affectations.indisponibilites();
    }

    @PostMapping("/indisponibilites")
    @ResponseStatus(HttpStatus.CREATED)
    public IndisponibiliteDto ajouterIndisponibilite(@Valid @RequestBody IndisponibiliteDto dto) {
        return affectations.ajouterIndisponibilite(dto);
    }

    @DeleteMapping("/indisponibilites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerIndisponibilite(@PathVariable UUID id) {
        affectations.supprimerIndisponibilite(id);
    }

    static ResponseEntity<byte[]> reponse(Document document, boolean calendrier) {
        return Telechargement.reponse(document.nom(), calendrier ? Telechargement.CALENDRIER : MediaType.APPLICATION_PDF, document.contenu());
    }
}
