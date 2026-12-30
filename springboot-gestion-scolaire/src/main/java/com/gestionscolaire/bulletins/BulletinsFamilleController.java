package com.gestionscolaire.bulletins;

import com.gestionscolaire.dto.BulletinsDtos.*;
import com.gestionscolaire.service.AdressePublique;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Bulletins, du côté des familles : dans leur espace, ou par le lien personnel et son code. */
@RestController
@RequiredArgsConstructor
public class BulletinsFamilleController {

    private static final String ACCES = "X-Bulletin-Acces", LIRE = "@securityService.recoitLesBulletins(#eleveId, authentication)";

    private final RemiseBulletins remise;
    private final LienBulletin lien;
    private final AdressePublique adresse;

    @GetMapping("/api/espace-eleve/bulletins/{eleveId}")
    @PreAuthorize(LIRE)
    public List<BulletinFamilleDto> bulletins(@PathVariable UUID eleveId) {
        return remise.deLaFamille(eleveId);
    }

    @GetMapping("/api/espace-eleve/bulletins/{eleveId}/{id}/pdf")
    @PreAuthorize(LIRE)
    public ResponseEntity<byte[]> pdf(@PathVariable UUID eleveId, @PathVariable UUID id) {
        return BulletinsController.document(remise.pdfDeLaFamille(eleveId, id), "bulletin");
    }

    @PostMapping("/api/espace-eleve/bulletins/{eleveId}/{id}/confirmer")
    @PreAuthorize(LIRE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmer(@PathVariable UUID eleveId, @PathVariable UUID id) {
        remise.confirmer(eleveId, id);
    }

    // --- Lien personnel, sans compte. Le code et l'accès voyagent hors de l'adresse. ---

    @GetMapping("/api/public/bulletins/{jeton}")
    public LienBulletinDto lien(@PathVariable String jeton) {
        return dans(jeton, () -> lien.lire(jeton));
    }

    @PostMapping("/api/public/bulletins/{jeton}/code")
    public LienBulletinDto code(@PathVariable String jeton) {
        return dans(jeton, () -> lien.envoyerCode(jeton));
    }

    @PostMapping("/api/public/bulletins/{jeton}/ouvrir")
    public BulletinOuvertDto ouvrir(@PathVariable String jeton, @Valid @RequestBody CodeDto dto) {
        return dans(jeton, () -> lien.ouvrir(jeton, dto.code()));
    }

    @GetMapping("/api/public/bulletins/{jeton}/pdf")
    public ResponseEntity<byte[]> pdfDuLien(@PathVariable String jeton, @RequestHeader(ACCES) String acces) {
        byte[] pdf = dans(jeton, () -> lien.pdf(jeton, acces));
        return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore()).headers(BulletinsController.document(pdf, "bulletin").getHeaders()).body(pdf);
    }

    @PostMapping("/api/public/bulletins/{jeton}/confirmer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmerDuLien(@PathVariable String jeton, @RequestHeader(ACCES) String acces) {
        dans(jeton, () -> {
            lien.confirmer(jeton, acces);
            return null;
        });
    }

    private <T> T dans(String jeton, Supplier<T> action) {
        return adresse.dans(lien.ecole(jeton).toString(), e -> true, action);
    }
}
