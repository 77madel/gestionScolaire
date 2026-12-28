package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.DocumentOfficiel;
import com.gestionscolaire.universite.repository.DocumentOfficielRepository;
import com.gestionscolaire.universite.web.DiplomeDtos.ContenuDocument;
import com.gestionscolaire.universite.web.DiplomeDtos.DocumentPublicDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Vérification publique d'une attestation ou d'un diplôme (EF-DIP-04, PR-18). Les numéros se suivent : avec un numéro, il faut aussi le nom écrit
 * sur le document, et les essais sont comptés, pour que personne ne puisse collecter les noms des diplômés.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VerificationDocument {

    private static final int ESSAIS_PAR_HEURE = 10;
    private static final int NUMEROS_SUIVIS = 5000;
    private static final String INCONNU = "Aucun document ne correspond.";

    private final DocumentOfficielRepository documentRepository;
    private final DiplomeService diplomeService;
    private final AccesPublic accesPublic;

    /** Échecs récents par numéro ; les plus anciens numéros sont oubliés. */
    private final Map<String, Deque<Instant>> echecs = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Deque<Instant>> ancien) {
            return size() > NUMEROS_SUIVIS;
        }
    };

    public DocumentPublicDto parCode(String code) {
        DocumentOfficiel d = documentRepository.findByCode(code.trim().toUpperCase(Locale.ROOT)).orElseThrow(() -> new ResourceNotFoundException(INCONNU));
        return accesPublic.dans(d.getEtablissementId().toString(), () -> presenter(d));
    }

    public DocumentPublicDto parNumero(String universite, String numero, String nom) {
        return accesPublic.dans(universite, () -> {
            String cherche = numero.trim().toUpperCase(Locale.ROOT);
            String cle = TenantContext.get() + cherche;
            exigerEssai(cle);
            return documentRepository.findByEtablissementIdAndNumero(TenantContext.get(), cherche).map(this::presenter).filter(d -> simplifier(d.nom()).equals(simplifier(nom)))
                    .orElseThrow(() -> {
                        noterEchec(cle);
                        return new ResourceNotFoundException(INCONNU);
                    });
        });
    }

    @Transactional(readOnly = true)
    public String universite(String identifiant) {
        return accesPublic.dans(identifiant, accesPublic::nomUniversite);
    }

    private synchronized void exigerEssai(String cle) {
        Deque<Instant> essais = echecs.getOrDefault(cle, new ArrayDeque<>());
        essais.removeIf(e -> e.isBefore(Instant.now().minus(Duration.ofHours(1))));
        if (essais.size() >= ESSAIS_PAR_HEURE) {
            throw new RegleGestionException("Trop d'essais pour ce numéro. Réessayez dans une heure, ou scannez le QR code.");
        }
    }

    private synchronized void noterEchec(String cle) {
        echecs.computeIfAbsent(cle, k -> new ArrayDeque<>()).add(Instant.now());
    }

    private static String simplifier(String nom) {
        return Normalizer.normalize(nom, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    private DocumentPublicDto presenter(DocumentOfficiel d) {
        ContenuDocument c = diplomeService.lire(d);
        return new DocumentPublicDto(d.getType(), d.getEtat(), c.universite(), d.getNumero(), c.nom(), c.prenom(), c.diplome(), c.formation(), c.annee(), d.getEmisLe());
    }
}
