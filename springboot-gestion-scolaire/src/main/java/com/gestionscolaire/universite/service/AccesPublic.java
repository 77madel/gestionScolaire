package com.gestionscolaire.universite.service;

import com.gestionscolaire.controller.VitrinePubliqueController;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Pages publiques d'une université, sans compte : l'adresse désigne l'université, et un code de 60 bits
 * tiré au hasard, trop long pour être deviné, ouvre un dossier. Seule son empreinte est gardée.
 */
@Component
@RequiredArgsConstructor
public class AccesPublic {

    /** Sans I, O, 0 ni 1, que l'on confond en recopiant. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LONGUEUR_CODE = 12;
    private static final SecureRandom HASARD = new SecureRandom();

    private final EtablissementRepository etablissementRepository;

    /** Travaille au nom de l'université de l'adresse, même si le navigateur porte la session d'un autre établissement. */
    public <T> T dans(String universite, Supplier<T> action) {
        UUID precedent = TenantContext.get();
        TenantContext.set(universite(universite));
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

    /** Fin de l'adresse publique : le nom si aucune autre université ne le porte, sinon l'identifiant. */
    public String identifiantPublic() {
        Etablissement universite = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        String nom = VitrinePubliqueController.slugifier(universite.getNom());
        return !nom.isEmpty() && universites(nom).size() == 1 ? nom : universite.getId().toString();
    }

    String nomUniversite() {
        return etablissementRepository.findById(TenantContext.get()).map(Etablissement::getNom).orElseThrow();
    }

    /** Université désignée par son nom en minuscules avec des tirets, ou par son identifiant. */
    private UUID universite(String identifiant) {
        Optional<Etablissement> trouvee;
        try {
            trouvee = etablissementRepository.findById(UUID.fromString(identifiant));
        } catch (IllegalArgumentException pasUnUuid) {
            List<Etablissement> homonymes = universites(VitrinePubliqueController.slugifier(identifiant));
            trouvee = homonymes.size() == 1 ? Optional.of(homonymes.get(0)) : Optional.empty();
        }
        return trouvee.filter(AccesPublic::estUniversiteActive).map(Etablissement::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Cette page n'existe pas."));
    }

    private List<Etablissement> universites(String nom) {
        return etablissementRepository.findAll().stream().filter(AccesPublic::estUniversiteActive)
                .filter(e -> VitrinePubliqueController.slugifier(e.getNom()).equals(nom)).toList();
    }

    private static boolean estUniversiteActive(Etablissement e) {
        return e.isStatutActif() && e.getProfil().moduleActif(Module.LMD);
    }

    // --- Codes ---

    static String tirerCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LONGUEUR_CODE; i++) {
            if (i > 0 && i % 4 == 0) {
                code.append('-');
            }
            code.append(ALPHABET.charAt(HASARD.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    static String empreinte(String code) {
        String saisi = code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(saisi.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** empreinte : null si aucun code n'a encore été remis. */
    static boolean correspond(String code, String empreinte) {
        return empreinte != null && MessageDigest.isEqual(empreinte.getBytes(StandardCharsets.US_ASCII),
                empreinte(code).getBytes(StandardCharsets.US_ASCII));
    }
}
