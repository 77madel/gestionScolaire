package com.gestionscolaire.pilotage;

import com.gestionscolaire.dto.PilotageEcoleDtos.*;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.pdf.PagePdf;
import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.service.ClasseurSimple.Feuille;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.IntStream;

/** Les statistiques en PDF et en Excel, pour l'école et pour l'administration (STA-03). */
final class FichiersPilotage {

    private static final PDType1Font GRAS = PDType1Font.HELVETICA_BOLD, NORMAL = PDType1Font.HELVETICA;
    private static final PDRectangle PAYSAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    /** Au-delà, un tableau des âges ne tient plus dans la largeur : le reste passe en dessous. */
    private static final int AGES_PAR_TABLEAU = 12;

    private FichiersPilotage() {
    }

    // --- Résultats d'une période ---

    private static final List<String> CLASSES = List.of("Classe", "Niveau", "Élèves", "Bulletins", "Moyenne", "Plus basse", "Plus haute", "Ont la moyenne"),
            MATIERES = List.of("Classe", "Matière", "Enseignant", "Élèves notés", "Moyenne", "Plus basse", "Plus haute", "Ont la moyenne");

    static byte[] excel(ResultatsPeriodeDto r) {
        List<String> tranches = new ArrayList<>(MATIERES);
        IntStream.range(0, 10).forEach(i -> tranches.add(i * 10 + (i == 9 ? " à 100 %" : " à " + (i + 1) * 10 + " %")));
        return ClasseurSimple.generer(List.of(
                new Feuille("Classes", CLASSES, r.classes().stream().filter(c -> c.generale() != null).map(c -> suite(List.of(c.classe(), c.niveau(), c.eleves(), c.generale().notes()), c.generale())).toList()),
                new Feuille("Matières", tranches, r.classes().stream().flatMap(c -> c.matieres().stream().map(m -> {
                    List<Object> ligne = suite(List.of(c.classe(), m.matiere(), m.enseignant(), m.chiffres().notes()), m.chiffres());
                    ligne.addAll(m.chiffres().repartition());
                    return ligne;
                })).toList())));
    }

    private static List<Object> suite(List<Object> debut, ChiffresDto c) {
        List<Object> ligne = new ArrayList<>(debut);
        ligne.addAll(List.of(ou(c.moyenne()), ou(c.min()), ou(c.max()), c.reussite() == null ? "" : c.reussite() + " %"));
        return ligne;
    }

    static byte[] pdf(String ecole, ResultatsPeriodeDto r) {
        String titre = "Résultats, " + r.periode() + " " + r.annee();
        return document(PDRectangle.A4, ecole, titre, page -> {
            List<ClasseResultatsDto> avecGenerale = r.classes().stream().filter(c -> c.generale() != null).toList();
            if (!avecGenerale.isEmpty()) {
                section(page, "Par classe");
                tableau(page, new float[]{0.2f, 0.18f, 0.1f, 0.12f, 0.1f, 0.1f, 0.1f, 0.1f}, List.of("Classe", "Niveau", "Élèves", "Bulletins", "Moyenne", "Basse", "Haute", "Réussite"),
                        avecGenerale.stream().map(c -> List.of(c.classe(), c.niveau(), "" + c.eleves(), "" + c.generale().notes(), note(c.generale().moyenne()), note(c.generale().min()), note(c.generale().max()), pourcent(c.generale().reussite()))).toList());
            }
            for (ClasseResultatsDto c : r.classes()) {
                page.reserver(80);
                section(page, c.classe() + ", notes sur " + c.bareme());
                tableau(page, new float[]{0.27f, 0.29f, 0.08f, 0.09f, 0.09f, 0.09f, 0.09f}, List.of("Matière", "Enseignant", "Notés", "Moyenne", "Basse", "Haute", "Réussite"),
                        c.matieres().stream().map(m -> List.of(m.matiere(), m.enseignant(), "" + m.chiffres().notes(), note(m.chiffres().moyenne()), note(m.chiffres().min()), note(m.chiffres().max()), pourcent(m.chiffres().reussite()))).toList());
            }
            page.espace(10);
            page.paragraphe("Réussite : part des élèves qui ont au moins la moitié des points.", 9);
        });
    }

    // --- D'une année à l'autre ---

    static byte[] excel(List<AnneeResultatsDto> annees) {
        return ClasseurSimple.generer(List.of(
                new Feuille("Années", List.of("Année", "Élèves", "Filles", "Ont la moyenne", "Passages", "Redoublements", "Taux de passage", "Abandons"),
                        annees.stream().map(a -> List.of(a.annee(), a.eleves(), a.filles(), pourcent(a.reussite()), a.passages(), a.redoublements(), pourcent(a.tauxPassage()), a.abandons())).toList()),
                new Feuille("Examens", List.of("Année", "Examen", "Présents", "Admis", "Taux d'admis", "Avaient la moyenne à l'école"),
                        annees.stream().flatMap(a -> a.examens().stream().map(e -> List.of(a.annee(), e.examen(), e.presentes(), e.admis(), pourcent(e.taux()), pourcent(e.interne())))).toList())));
    }

    // --- États pour l'administration ---

    private static final List<String> NIVEAUX = List.of("Niveau", "Classes", "Garçons", "Filles", "Total", "Nouveaux G", "Nouveaux F", "Redoublants G", "Redoublants F", "Abandons G", "Abandons F");

    private static List<List<Integer>> chiffres(EtatStatistiqueDto e) {
        List<List<Integer>> lignes = new ArrayList<>(e.niveaux().stream().map(n -> List.of(n.classes(), n.garcons(), n.filles(), n.garcons() + n.filles(), n.nouveauxGarcons(), n.nouvellesFilles(), n.redoublants(), n.redoublantes(), n.abandonsGarcons(), n.abandonsFilles())).toList());
        lignes.add(IntStream.range(0, NIVEAUX.size() - 1).mapToObj(c -> lignes.stream().mapToInt(l -> l.get(c)).sum()).toList());
        return lignes;
    }

    private static String niveau(EtatStatistiqueDto e, int ligne) {
        return ligne < e.niveaux().size() ? e.niveaux().get(ligne).niveau() : "Total";
    }

    static byte[] excel(EtatStatistiqueDto e) {
        List<List<Integer>> chiffres = chiffres(e);
        List<String> ages = new ArrayList<>(List.of("Niveau", "Sexe"));
        e.ages().ages().forEach(a -> ages.add(a + " ans"));
        List<List<?>> parAge = new ArrayList<>();
        for (LigneAgeDto l : e.ages().niveaux()) {
            parAge.add(concat(List.of(l.niveau(), "Garçons"), l.garcons()));
            parAge.add(concat(List.of(l.niveau(), "Filles"), l.filles()));
        }
        return ClasseurSimple.generer(List.of(
                new Feuille("Présentation", List.of("École", e.ecole()), List.of(List.of("Année scolaire", e.annee()), List.of("Situation au", Francs.DATE.format(e.au())), List.of("Âge", "Atteint au 31 décembre " + e.anneeAge()))),
                new Feuille("Effectifs", NIVEAUX, IntStream.range(0, chiffres.size()).mapToObj(i -> concat(List.of(niveau(e, i)), chiffres.get(i))).toList()),
                new Feuille("Âges", ages, parAge),
                new Feuille("Statut des élèves", List.of("Statut", "Garçons", "Filles", "Total"), repartition(e.statuts())),
                new Feuille("Départs", List.of("Motif", "Garçons", "Filles", "Total"), repartition(e.departs())),
                new Feuille("Personnel", List.of("Personnel", "Hommes", "Femmes", "Non précisé", "Total"), e.personnel().stream().map(p -> List.of(p.libelle(), p.hommes(), p.femmes(), p.nonPrecise(), p.hommes() + p.femmes() + p.nonPrecise())).toList()),
                new Feuille("Diplômes", List.of("Diplôme des enseignants", "Nombre"), e.diplomes().stream().map(d -> List.of(d.libelle(), d.nombre())).toList())));
    }

    private static List<Object> concat(List<?> debut, List<?> fin) {
        List<Object> ligne = new ArrayList<>(debut);
        ligne.addAll(fin);
        return ligne;
    }

    private static List<List<Object>> repartition(List<RepartitionDto> lignes) {
        return lignes.stream().map(r -> List.<Object>of(r.libelle(), r.garcons(), r.filles(), r.garcons() + r.filles())).toList();
    }

    static byte[] pdf(EtatStatistiqueDto e) {
        return document(PAYSAGE, e.ecole(), "État statistique au " + Francs.DATE.format(e.au()) + ", année " + e.annee(), page -> {
            section(page, "Élèves par niveau (G : garçons, F : filles)");
            List<List<Integer>> chiffres = chiffres(e);
            tableau(page, parts(0.2f, 10), NIVEAUX, IntStream.range(0, chiffres.size()).mapToObj(i -> textes(concat(List.of(niveau(e, i)), chiffres.get(i)))).toList());
            for (int d = 0; d < e.ages().ages().size(); d += AGES_PAR_TABLEAU) {
                int debut = d, fin = Math.min(e.ages().ages().size(), d + AGES_PAR_TABLEAU);
                section(page, "Élèves par âge, atteint au 31 décembre " + e.anneeAge());
                List<List<String>> lignes = new ArrayList<>();
                for (LigneAgeDto l : e.ages().niveaux()) {
                    lignes.add(textes(concat(List.of(l.niveau() + ", garçons"), l.garcons().subList(debut, fin))));
                    lignes.add(textes(concat(List.of(l.niveau() + ", filles"), l.filles().subList(debut, fin))));
                }
                tableau(page, parts(0.28f, fin - debut), textes(concat(List.of("Niveau"), e.ages().ages().subList(debut, fin).stream().map(a -> a + " ans").toList())), lignes);
            }
            float[] quatre = parts(0.4f, 3);
            section(page, "Statut des élèves");
            tableau(page, quatre, List.of("Statut", "Garçons", "Filles", "Total"), repartition(e.statuts()).stream().map(FichiersPilotage::textes).toList());
            section(page, "Départs depuis la rentrée");
            tableau(page, quatre, List.of("Motif", "Garçons", "Filles", "Total"), repartition(e.departs()).stream().map(FichiersPilotage::textes).toList());
            section(page, "Personnel");
            tableau(page, parts(0.4f, 4), List.of("Personnel", "Hommes", "Femmes", "Non précisé", "Total"), e.personnel().stream().map(p -> textes(List.of(p.libelle(), p.hommes(), p.femmes(), p.nonPrecise(), p.hommes() + p.femmes() + p.nonPrecise()))).toList());
            section(page, "Diplômes des enseignants");
            tableau(page, new float[]{0.6f, 0.4f}, List.of("Diplôme", "Nombre"), e.diplomes().stream().map(x -> List.of(x.libelle(), "" + x.nombre())).toList());
            page.espace(20);
            page.reserver(70);
            page.colonnes(new float[]{page.largeur() / 2, page.largeur() / 2}, NORMAL, 10, List.of("Fait le ........................", "La direction (signature et cachet)"));
        });
    }

    // --- Synthèse de la semaine : une seule page, donc un nombre de lignes compté ---

    record Mesure(String libelle, String semaine, String avant) {
    }

    static byte[] synthese(String ecole, String semaine, List<Mesure> mesures, List<PointDto> points, List<ClasseTableauDto> classes, List<String> appels, List<String> notes) {
        return document(PDRectangle.A4, ecole, "Synthèse de la semaine, " + semaine, page -> {
            section(page, "En bref");
            tableau(page, new float[]{0.5f, 0.25f, 0.25f}, List.of("", "Cette semaine", "Semaine d'avant"), mesures.stream().map(m -> List.of(m.libelle(), m.semaine(), m.avant())).toList());
            section(page, "À traiter");
            tableau(page, new float[]{0.1f, 0.48f, 0.42f}, List.of("Nombre", "Quoi", "Précision"), points.stream().map(p -> List.of("" + p.nombre(), p.titre(), p.detail())).toList());
            section(page, "Classes où il manque le plus d'élèves, sur 30 jours");
            tableau(page, new float[]{0.4f, 0.3f, 0.3f}, List.of("Classe", "Élèves", "Absences"), classes.stream().map(c -> List.of(c.classe(), "" + c.eleves(), taux(c.absences()))).toList());
            section(page, "Appels non faits");
            tableau(page, new float[]{1f}, List.of("Enseignant"), appels.stream().map(List::of).toList());
            section(page, "Notes qui manquent");
            tableau(page, new float[]{1f}, List.of("Enseignant"), notes.stream().map(List::of).toList());
        });
    }

    // --- Mise en page ---

    @FunctionalInterface
    private interface Contenu {
        void ecrire(PagePdf page) throws IOException;
    }

    private static byte[] document(PDRectangle format, String ecole, String titre, Contenu contenu) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            try (PagePdf page = new PagePdf(document, format, titre)) {
                page.texte(ecole, NORMAL, 10);
                page.espace(6);
                page.centre(titre, GRAS, 14);
                contenu.ecrire(page);
            }
            document.save(sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Document impossible à écrire", e);
        }
    }

    private static void section(PagePdf page, String titre) throws IOException {
        page.reserver(60);
        page.espace(10);
        page.texte(titre, GRAS, 11);
        page.espace(2);
    }

    /** L'en-tête revient en haut de chaque page. */
    private static void tableau(PagePdf page, float[] parts, List<String> entetes, List<List<String>> lignes) throws IOException {
        if (lignes.isEmpty()) {
            page.texte("Rien à signaler.", NORMAL, 10);
            return;
        }
        float[] largeurs = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            largeurs[i] = parts[i] * page.largeur();
        }
        page.rangee(largeurs, GRAS, 9, true, entetes);
        for (List<String> ligne : lignes) {
            if (page.reserver(PagePdf.LIGNE)) {
                page.rangee(largeurs, GRAS, 9, true, entetes);
            }
            page.rangee(largeurs, NORMAL, 9, false, ligne);
        }
    }

    private static float[] parts(float premiere, int autres) {
        float[] parts = new float[autres + 1];
        Arrays.fill(parts, (1 - premiere) / autres);
        parts[0] = premiere;
        return parts;
    }

    private static List<String> textes(List<?> valeurs) {
        return valeurs.stream().map(String::valueOf).toList();
    }

    private static Object ou(BigDecimal valeur) {
        return valeur == null ? "" : valeur;
    }

    static String note(BigDecimal valeur) {
        return valeur == null ? "" : valeur.toPlainString().replace('.', ',');
    }

    static String pourcent(Integer valeur) {
        return valeur == null ? "" : valeur + " %";
    }

    static String taux(Double valeur) {
        return valeur == null ? "aucun appel" : (valeur % 1 == 0 ? "" + valeur.longValue() : valeur.toString().replace('.', ',')) + " %";
    }
}
