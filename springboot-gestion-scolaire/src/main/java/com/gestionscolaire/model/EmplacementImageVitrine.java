package com.gestionscolaire.model;

import java.util.Arrays;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Emplacements des photos du site vitrine, portées par l'établissement (cf. V44). Le code est
 * celui utilisé dans les URL : /api/vitrine/images/{code} et /api/public/vitrine/{id}/images/{code}.
 */
public enum EmplacementImageVitrine {
    HERO("hero", Etablissement::getVitrineImageHero, Etablissement::setVitrineImageHero),
    A_PROPOS_1("a-propos-1", Etablissement::getVitrineImageAPropos1, Etablissement::setVitrineImageAPropos1),
    A_PROPOS_2("a-propos-2", Etablissement::getVitrineImageAPropos2, Etablissement::setVitrineImageAPropos2),
    CTA("cta", Etablissement::getVitrineImageCta, Etablissement::setVitrineImageCta);

    private final String code;
    private final Function<Etablissement, String> lecteur;
    private final BiConsumer<Etablissement, String> ecrivain;

    EmplacementImageVitrine(String code, Function<Etablissement, String> lecteur, BiConsumer<Etablissement, String> ecrivain) {
        this.code = code;
        this.lecteur = lecteur;
        this.ecrivain = ecrivain;
    }

    public String getCode() {
        return code;
    }

    public String lire(Etablissement etablissement) {
        return lecteur.apply(etablissement);
    }

    public void ecrire(Etablissement etablissement, String chemin) {
        ecrivain.accept(etablissement, chemin);
    }

    /** null si le code ne correspond à aucun emplacement. */
    public static EmplacementImageVitrine depuisCode(String code) {
        return Arrays.stream(values()).filter(e -> e.code.equals(code)).findFirst().orElse(null);
    }
}
