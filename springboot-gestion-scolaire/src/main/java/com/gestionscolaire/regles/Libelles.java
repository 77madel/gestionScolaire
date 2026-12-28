package com.gestionscolaire.regles;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Vocabulaire propre à un cycle ("élève" ou "étudiant", "classe" ou "groupe"...), pour que
 * l'interface n'affiche jamais le vocabulaire d'un autre cycle (scénario S1 du plan).
 */
public record Libelles(String eleve, String eleves, String classe, String classes, String carte) {

    public static final Libelles SCOLAIRE = new Libelles("élève", "élèves", "classe", "classes", "carte scolaire");
    public static final Libelles LYCEE = new Libelles("élève", "élèves", "classe", "classes", "carte de lycéen");
    public static final Libelles UNIVERSITAIRE = new Libelles("étudiant", "étudiants", "groupe", "groupes", "carte d'étudiant");

    /** Clé -> texte, tel que l'interface le consomme (pipe Angular "libelle"). */
    public Map<String, String> enCarte() {
        Map<String, String> carteLibelles = new LinkedHashMap<>();
        carteLibelles.put("eleve", eleve);
        carteLibelles.put("eleves", eleves);
        carteLibelles.put("classe", classe);
        carteLibelles.put("classes", classes);
        carteLibelles.put("carte", carte);
        return carteLibelles;
    }
}
