package com.gestionscolaire.universite.web;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.service.CandidatureEnLigneService;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AccesDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AccueilDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.DossierDto;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.OuvertureDto;
import com.gestionscolaire.universite.web.ScolariteDto.CandidatureSaisieDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Candidature en ligne, sans compte ni jeton (cf. SecurityConfig). Le numéro et le code voyagent en
 * en-têtes : dans l'adresse, ils resteraient dans les journaux et l'historique du navigateur.
 */
@RestController
@RequestMapping("/api/public/candidatures/{universite}")
@RequiredArgsConstructor
public class CandidatureEnLigneController {

    private static final String NUMERO = "X-Candidature-Numero";
    private static final String CODE = "X-Candidature-Code";

    private final CandidatureEnLigneService service;

    @GetMapping
    public AccueilDto accueil(@PathVariable String universite) {
        return dans(universite, service::accueil);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccesDto ouvrir(@PathVariable String universite, @Valid @RequestBody OuvertureDto dto) {
        return dans(universite, () -> service.ouvrir(dto));
    }

    @GetMapping("/dossier")
    public DossierDto dossier(@PathVariable String universite, @RequestHeader(NUMERO) String numero, @RequestHeader(CODE) String code) {
        return dans(universite, () -> service.dossier(numero, code));
    }

    @PutMapping("/dossier")
    public DossierDto enregistrer(@PathVariable String universite, @RequestHeader(NUMERO) String numero,
                                  @RequestHeader(CODE) String code, @Valid @RequestBody CandidatureSaisieDto dto) {
        return dans(universite, () -> service.enregistrer(numero, code, dto));
    }

    @PostMapping(value = "/dossier/pieces/{pieceId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DossierDto deposer(@PathVariable String universite, @RequestHeader(NUMERO) String numero, @RequestHeader(CODE) String code,
                              @PathVariable UUID pieceId, @RequestParam("fichier") MultipartFile fichier) {
        return dans(universite, () -> service.deposer(numero, code, pieceId, fichier));
    }

    @PostMapping("/dossier/envoyer")
    public DossierDto envoyer(@PathVariable String universite, @RequestHeader(NUMERO) String numero, @RequestHeader(CODE) String code) {
        return dans(universite, () -> service.envoyer(numero, code));
    }

    /** Travaille au nom de l'université de l'adresse, même si le navigateur porte la session d'un autre établissement. */
    private <T> T dans(String universite, Supplier<T> action) {
        UUID precedent = TenantContext.get();
        TenantContext.set(service.universite(universite));
        try {
            return action.get();
        } finally {
            if (precedent == null) {
                TenantContext.clear();
            } else {
                TenantContext.set(precedent);
            }
        }
    }
}
