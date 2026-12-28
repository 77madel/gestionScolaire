package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Campagne;
import com.gestionscolaire.universite.model.Candidature;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Points d'un candidat sur 100, selon les critères de sa campagne (EF-ADM-06). Les mêmes données donnent toujours les mêmes points. */
public final class ClassementCandidats {

    /** Points perdus, sur 100, par année écoulée depuis l'obtention du diplôme. */
    private static final int PERTE_PAR_AN = 20;

    private ClassementCandidats() {
    }

    /** detail : le calcul, critère par critère, dans l'ordre d'affichage. */
    public record Resultat(BigDecimal points, List<String> detail) {
    }

    public static Resultat calculer(Campagne campagne, Candidature c) {
        List<String> detail = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        if (campagne.getPoidsMoyenne() > 0) {
            BigDecimal part = c.getDiplomeMoyenne() == null ? BigDecimal.ZERO : c.getDiplomeMoyenne().multiply(BigDecimal.valueOf(5));
            total = total.add(ajouter(detail, "Moyenne", c.getDiplomeMoyenne() == null ? null : nombre(c.getDiplomeMoyenne()) + "/20", part, campagne.getPoidsMoyenne()));
        }
        if (campagne.getPoidsMention() > 0) {
            total = total.add(ajouter(detail, "Mention", c.getDiplomeMention(), BigDecimal.valueOf(mention(c.getDiplomeMention())), campagne.getPoidsMention()));
        }
        if (campagne.getPoidsSerie() > 0) {
            boolean voulue = c.getDiplomeSerie() != null && series(campagne.getSeriesPreferees()).contains(normaliser(c.getDiplomeSerie()));
            total = total.add(ajouter(detail, "Série", c.getDiplomeSerie(), BigDecimal.valueOf(voulue ? 100 : 0), campagne.getPoidsSerie()));
        }
        if (campagne.getPoidsAnciennete() > 0) {
            Integer annee = c.getDiplomeAnnee();
            int part = annee == null ? 0 : Math.max(0, 100 - PERTE_PAR_AN * Math.max(0, campagne.getDebut().getYear() - annee));
            total = total.add(ajouter(detail, "Année du diplôme", annee == null ? null : annee.toString(), BigDecimal.valueOf(part), campagne.getPoidsAnciennete()));
        }
        return new Resultat(total, detail);
    }

    /** part : la réussite sur ce critère, de 0 à 100. Les points gardés sont ceux affichés, arrondis au centième. */
    private static BigDecimal ajouter(List<String> detail, String critere, String valeur, BigDecimal part, int poids) {
        BigDecimal points = part.multiply(BigDecimal.valueOf(poids)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        detail.add(critere + " (" + (valeur == null || valeur.isBlank() ? "non donnée" : valeur.trim()) + ") : " + nombre(points) + " sur " + poids);
        return points;
    }

    private static int mention(String mention) {
        return switch (mention == null ? "" : normaliser(mention)) {
            case "excellent", "tres bien" -> 100;
            case "bien" -> 75;
            case "assez bien" -> 50;
            case "passable" -> 25;
            default -> 0;
        };
    }

    static Set<String> series(String preferees) {
        return preferees == null ? Set.of() : Arrays.stream(preferees.split("[,;]")).map(ClassementCandidats::normaliser)
                .filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }

    /** Sans accent, majuscule ni espace en trop : « Très  Bien » et « tres bien » se valent. */
    private static String normaliser(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static String nombre(BigDecimal valeur) {
        return valeur.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
}
