package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Module;
import com.gestionscolaire.security.CodeAcces;
import com.gestionscolaire.service.AdressePublique;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * Pages publiques d'une université, sans compte : l'adresse désigne l'université, et un code de 60 bits
 * tiré au hasard, trop long pour être deviné, ouvre un dossier. Seule son empreinte est gardée.
 */
@Component
@RequiredArgsConstructor
public class AccesPublic {

    private final AdressePublique adresse;

    /** Travaille au nom de l'université de l'adresse, même si le navigateur porte la session d'un autre établissement. */
    public <T> T dans(String universite, Supplier<T> action) {
        return adresse.dans(universite, AccesPublic::estUniversite, action);
    }

    /** Fin de l'adresse publique : le nom si aucune autre université ne le porte, sinon l'identifiant. */
    public String identifiantPublic() {
        return adresse.identifiant(AccesPublic::estUniversite);
    }

    String nomUniversite() {
        return adresse.nom();
    }

    private static boolean estUniversite(Etablissement e) {
        return e.getProfil().moduleActif(Module.LMD);
    }

    // --- Codes ---

    static String tirerCode() {
        return CodeAcces.tirerCode();
    }

    static String empreinte(String code) {
        return CodeAcces.empreinte(code);
    }

    static boolean correspond(String code, String empreinte) {
        return CodeAcces.correspond(code, empreinte);
    }
}
