package com.gestionscolaire.controller;

import com.gestionscolaire.dto.CarteEleveDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.enums.StatutCarte;
import com.gestionscolaire.service.CarteEleveService;
import com.gestionscolaire.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** La création se fait via POST /api/inscriptions/{id}/valider (cf. InscriptionController). */
@RestController
@RequestMapping("/api/cartes-eleves")
@RequiredArgsConstructor
public class CarteEleveController {

    private final CarteEleveService carteEleveService;

    @GetMapping("/{id}/pdf")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildCarte(#id, authentication)")
    public ResponseEntity<byte[]> telechargerPdf(@PathVariable UUID id) {
        CarteEleve carte = carteEleveService.findById(id);
        if (carte.getStatut() != StatutCarte.ACTIVE) {
            throw new RegleGestionException("Cette carte a été annulée ou a expiré : elle n'est plus téléchargeable.");
        }
        byte[] pdf = carteEleveService.pdf(carte);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"carte-" + carte.getEleve().getMatricule() + ".pdf\"")
                .body(pdf);
    }

    /** Le personnel scanne la carte : photo, nom, classe et validité (CRT-04). */
    @GetMapping("/controle/{code}")
    public com.gestionscolaire.dto.ControleCarteDto controler(@PathVariable String code) {
        return carteEleveService.controler(code);
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChildCarte(#id, authentication)")
    public CarteEleveDto findById(@PathVariable UUID id) {
        return toDto(carteEleveService.findById(id));
    }

    @GetMapping("/eleve/{eleveId}/historique")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public List<CarteEleveDto> historique(@PathVariable UUID eleveId) {
        return carteEleveService.historique(eleveId).stream().map(this::toDto).toList();
    }

    @GetMapping("/eleve/{eleveId}/active")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMINISTRATEUR','SECRETARIAT','ENSEIGNANT','RESPONSABLE_PEDAGOGIQUE') "
                    + "or @securityService.isSelfOrChild(#eleveId, authentication)")
    public CarteEleveDto derniereActive(@PathVariable UUID eleveId, @RequestParam UUID anneeScolaireId) {
        return toDto(carteEleveService.dernierePourAnnee(eleveId, anneeScolaireId));
    }

    /** Réémet une carte perdue/abîmée (nouvelle version, impression unitaire) - cf. CRT-06. */
    @PostMapping("/{id}/dupliquer")
    public CarteEleveDto dupliquer(@PathVariable UUID id) {
        return toDto(carteEleveService.dupliquer(id));
    }

    @PostMapping("/{id}/annuler")
    public ResponseEntity<Void> annuler(@PathVariable UUID id) {
        carteEleveService.annuler(id);
        return ResponseEntity.noContent().build();
    }

    private CarteEleveDto toDto(CarteEleve c) {
        return new CarteEleveDto(c.getId(), c.getEleve().getId(), c.getAnneeScolaire().getId(),
                c.getNumeroVersion(), carteEleveService.lien(c), c.getDateEdition(), c.getDateValidite(),
                c.getFichierPdf(), c.getStatut());
    }
}
