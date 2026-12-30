package com.gestionscolaire.regles;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Compare des noms écrits de plusieurs façons : Traoré et Traore, Mohamed et Mohamadou, Diallo et Djallo. */
public final class Orthographe {

    private static final Pattern MOHAMED = Pattern.compile("M[OUA][OUA]+M[AEIU]DU?");

    private Orthographe() {
    }

    /** Majuscules sans accents, mots séparés par une espace : même écriture que la colonne eleve.nom_recherche. */
    public static String sansAccents(String texte) {
        if (texte == null) {
            return "";
        }
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toUpperCase(Locale.ROOT)
                .replace('Ɛ', 'E').replace('Ɔ', 'O').replace('Ŋ', 'N').replace('Ɲ', 'N').trim().replaceAll("\\s+", " ");
    }

    /** Vrai si les deux textes ne diffèrent que par les accents, les majuscules et la ponctuation. */
    public static boolean pareils(String a, String b) {
        return lettres(a).equals(lettres(b));
    }

    private static String lettres(String texte) {
        return sansAccents(texte).replaceAll("[^A-Z]", "");
    }

    /** Vrai si les deux noms peuvent désigner la même personne. Un prénom composé ressemble à l'un de ses prénoms. */
    public static boolean proches(String a, String b) {
        List<String> premiers = sons(a);
        List<String> seconds = sons(b);
        if (premiers.isEmpty() || seconds.isEmpty()) {
            return false;
        }
        List<String> court = premiers.size() <= seconds.size() ? premiers : seconds;
        List<String> long_ = court == premiers ? seconds : premiers;
        return court.stream().allMatch(mot -> long_.stream().anyMatch(autre -> voisins(mot, autre)))
                || voisins(String.join("", premiers), String.join("", seconds));
    }

    private static List<String> sons(String texte) {
        return Arrays.stream(sansAccents(texte).replaceAll("[’']", "").split("[^A-Z]+")).filter(m -> !m.isEmpty()).map(Orthographe::son).collect(Collectors.toList());
    }

    /** Écriture simplifiée d'un mot, d'après les façons d'écrire courantes au Mali. */
    private static String son(String mot) {
        String s = mot.replace("PH", "F").replace("TH", "T").replace("OU", "U").replace("W", "U").replace("DJ", "J").replace("Y", "I")
                .replaceAll("DI(?=[AEOU])", "J").replaceAll("GN|NI(?=[AEOU])", "N").replaceAll("CK|QU|Q", "K").replaceAll("C(?=[EI])", "S").replace("C", "K")
                .replace("Z", "S").replace("H", "");
        if (MOHAMED.matcher(s.replaceAll("([^AEIOU])\\1+", "$1")).matches()) {
            return "MOAMED";
        }
        return s.replaceAll("(.)\\1+", "$1");
    }

    private static boolean voisins(String a, String b) {
        if (a.equals(b)) {
            return true;
        }
        int taille = Math.max(a.length(), b.length());
        int admis = taille >= 9 ? 2 : taille >= 5 ? 1 : 0;
        return Math.abs(a.length() - b.length()) <= admis && !Set.of(a, b).contains("MOAMED") && ecart(a, b) <= admis;
    }

    /** Nombre de lettres à changer, ajouter ou ôter. */
    private static int ecart(String a, String b) {
        int[] ligne = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            ligne[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int diagonale = ligne[0];
            ligne[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int haut = ligne[j];
                ligne[j] = Math.min(Math.min(ligne[j], ligne[j - 1]) + 1, diagonale + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                diagonale = haut;
            }
        }
        return ligne[b.length()];
    }
}
