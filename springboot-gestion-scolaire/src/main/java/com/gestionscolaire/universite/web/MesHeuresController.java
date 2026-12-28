package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.regles.ModuleRequis;
import com.gestionscolaire.universite.model.EtapeHeure;
import com.gestionscolaire.universite.service.ContratService;
import com.gestionscolaire.universite.service.DossierEnseignantService;
import com.gestionscolaire.universite.service.EtatVacationService;
import com.gestionscolaire.universite.service.HeureService;
import com.gestionscolaire.universite.web.VacationDtos.FicheEnseignantDto;
import com.gestionscolaire.universite.web.VacationDtos.HeuresDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** L'enseignant suit son service, ses heures, ses contrats et ses paiements. */
@RestController
@RequestMapping("/api/universite/mes-heures")
@ModuleRequis(Module.LMD)
@RequiredArgsConstructor
public class MesHeuresController {

    private final DossierEnseignantService dossiers;
    private final HeureService heures;
    private final ContratService contrats;
    private final EtatVacationService etats;

    @GetMapping
    public FicheEnseignantDto fiche(@RequestParam UUID annee) {
        return dossiers.laMienne(annee);
    }

    @GetMapping("/seances")
    public HeuresDto seances(@RequestParam UUID annee, @RequestParam(required = false) EtapeHeure etape) {
        return heures.lesMiennes(annee, etape);
    }

    @GetMapping("/service")
    public ResponseEntity<byte[]> service(@RequestParam UUID annee) {
        return VacationController.pdf(dossiers.leMien(annee));
    }

    @GetMapping("/document")
    public ResponseEntity<byte[]> document(@RequestParam UUID annee) {
        return VacationController.pdf(heures.lesMiennes(annee));
    }

    @GetMapping("/contrats/{id}")
    public ResponseEntity<byte[]> contrat(@PathVariable UUID id) {
        return VacationController.pdf(contrats.leMien(id));
    }

    @GetMapping("/etats/{id}")
    public ResponseEntity<byte[]> etat(@PathVariable UUID id) {
        return VacationController.pdf(etats.leMien(id));
    }
}
