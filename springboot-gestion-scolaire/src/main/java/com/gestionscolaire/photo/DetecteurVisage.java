package com.gestionscolaire.photo;

import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Trouve les visages de face sur une image en gris, sans service extérieur : aucune photo d'élève ne sort du serveur. Méthode de Viola et Jones,
 * avec le modèle et les réglages d'OpenCV (cf. photo/visage.txt).
 */
@Component
class DetecteurVisage {

    /** Côté de la fenêtre du modèle. */
    private static final int F = 20;
    private static final double PAS = 1.1, ECART = 0.2;
    /** Fenêtres voisines d'accord entre elles : une seule ne suffit pas. */
    private static final int VOISINES = 3;

    /** Une image en gris, de 0 à 255. */
    record Gris(int largeur, int hauteur, int[] points) {
    }

    /** surete : nombre de fenêtres voisines d'accord. Un vrai visage en a beaucoup, une erreur peu. */
    record Visage(int x, int y, int cote, int surete) {
    }

    private record Arbre(int[] suites, int[] zones, double[] seuils, double[] feuilles) {
    }

    private record Etage(double seuil, List<Arbre> arbres) {
    }

    private final List<Etage> etages = new ArrayList<>();
    /** Pour chaque zone, des rectangles : x, y, largeur, hauteur, poids. */
    private final int[][] zones;

    DetecteurVisage() {
        List<int[]> lues = new ArrayList<>();
        try (InputStream flux = DetecteurVisage.class.getResourceAsStream("/photo/visage.txt"); BufferedReader lignes = new BufferedReader(new InputStreamReader(flux, StandardCharsets.UTF_8))) {
            for (String ligne; (ligne = lignes.readLine()) != null; ) {
                String[] m = ligne.split(" ");
                switch (m[0]) {
                    case "S" -> etages.add(new Etage(Double.parseDouble(m[1]), new ArrayList<>()));
                    case "A" -> etages.get(etages.size() - 1).arbres().add(new Arbre(new int[]{entier(m, 1), entier(m, 2), entier(m, 5), entier(m, 6)}, new int[]{entier(m, 3), entier(m, 7)},
                            new double[]{Double.parseDouble(m[4]), Double.parseDouble(m[8])}, new double[]{Double.parseDouble(m[9]), Double.parseDouble(m[10]), Double.parseDouble(m[11])}));
                    case "Z" -> lues.add(Arrays.stream(m).skip(1).mapToInt(Integer::parseInt).toArray());
                    default -> {
                        // Licence et explications.
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Modèle de visage illisible", e);
        }
        zones = lues.toArray(int[][]::new);
    }

    private static int entier(String[] mots, int i) {
        return Integer.parseInt(mots[i]);
    }

    /** Du plus sûr au moins sûr. */
    List<Visage> chercher(Gris image, int coteMin) {
        List<Visage> trouves = new ArrayList<>();
        for (double echelle = Math.max(1, coteMin / (double) F); F * echelle <= Math.min(image.largeur(), image.hauteur()); echelle *= PAS) {
            chercher(reduire(image, echelle), echelle, trouves);
        }
        return regrouper(trouves);
    }

    private void chercher(Gris g, double echelle, List<Visage> trouves) {
        int l = g.largeur() + 1, pas = echelle > 2 ? 1 : 2;
        int[] sommes = new int[l * (g.hauteur() + 1)];
        long[] carres = new long[sommes.length];
        for (int y = 0; y < g.hauteur(); y++) {
            int somme = 0;
            long carre = 0;
            for (int x = 0; x < g.largeur(); x++) {
                int p = g.points()[y * g.largeur() + x];
                somme += p;
                carre += (long) p * p;
                sommes[(y + 1) * l + x + 1] = sommes[y * l + x + 1] + somme;
                carres[(y + 1) * l + x + 1] = carres[y * l + x + 1] + carre;
            }
        }
        // Les zones, en positions dans le tableau des sommes de cette taille d'image.
        int[][] positions = new int[zones.length][];
        for (int z = 0; z < zones.length; z++) {
            int[] lue = zones[z], p = new int[lue.length];
            for (int r = 0; r < lue.length; r += 5) {
                p[r] = lue[r + 1] * l + lue[r];
                p[r + 1] = p[r] + lue[r + 2];
                p[r + 2] = p[r] + lue[r + 3] * l;
                p[r + 3] = p[r + 2] + lue[r + 2];
                p[r + 4] = lue[r + 4];
            }
            positions[z] = p;
        }
        int cadre = F - 2;
        double aire = cadre * cadre;
        for (int y = 0; y + F <= g.hauteur(); y += pas) {
            for (int x = 0; x + F <= g.largeur(); x += pas) {
                int ici = y * l + x, a = ici + l + 1, b = a + cadre, c = a + cadre * l, d = c + cadre;
                double somme = sommes[d] - sommes[b] - sommes[c] + sommes[a], carre = carres[d] - carres[b] - carres[c] + carres[a];
                double contraste = aire * carre - somme * somme;
                if (contraste > 0 && passe(sommes, positions, ici, Math.sqrt(contraste))) {
                    trouves.add(new Visage((int) Math.round(x * echelle), (int) Math.round(y * echelle), (int) Math.round(F * echelle), 1));
                }
            }
        }
    }

    private boolean passe(int[] sommes, int[][] positions, int ici, double norme) {
        for (Etage etage : etages) {
            double total = 0;
            for (Arbre arbre : etage.arbres()) {
                int noeud = 0;
                do {
                    int[] p = positions[arbre.zones()[noeud]];
                    long valeur = 0;
                    for (int r = 0; r < p.length; r += 5) {
                        valeur += (long) p[r + 4] * (sommes[ici + p[r]] - sommes[ici + p[r + 1]] - sommes[ici + p[r + 2]] + sommes[ici + p[r + 3]]);
                    }
                    noeud = arbre.suites()[2 * noeud + (valeur < arbre.seuils()[noeud] * norme ? 0 : 1)];
                } while (noeud > 0);
                total += arbre.feuilles()[-noeud];
            }
            if (total < etage.seuil()) {
                return false;
            }
        }
        return true;
    }

    private static List<Visage> regrouper(List<Visage> trouves) {
        List<List<Visage>> groupes = new ArrayList<>();
        for (Visage v : trouves) {
            List<List<Visage>> siens = groupes.stream().filter(g -> g.stream().anyMatch(o -> proches(o, v))).toList();
            List<Visage> groupe = siens.isEmpty() ? new ArrayList<>() : siens.get(0);
            if (siens.isEmpty()) {
                groupes.add(groupe);
            }
            for (List<Visage> autre : siens.subList(Math.min(1, siens.size()), siens.size())) {
                groupe.addAll(autre);
                groupes.removeIf(g -> g == autre);
            }
            groupe.add(v);
        }
        return groupes.stream().filter(g -> g.size() > VOISINES).map(g -> new Visage(moyenne(g, 0), moyenne(g, 1), moyenne(g, 2), g.size())).sorted((a, b) -> b.surete() - a.surete()).toList();
    }

    private static int moyenne(List<Visage> groupe, int quoi) {
        return (int) Math.round(groupe.stream().mapToInt(v -> quoi == 0 ? v.x() : quoi == 1 ? v.y() : v.cote()).average().orElse(0));
    }

    private static boolean proches(Visage a, Visage b) {
        double d = ECART * Math.min(a.cote(), b.cote());
        return Math.abs(a.x() - b.x()) <= d && Math.abs(a.y() - b.y()) <= d && Math.abs(a.x() + a.cote() - b.x() - b.cote()) <= d && Math.abs(a.y() + a.cote() - b.y() - b.cote()) <= d;
    }

    /** Entre quatre points voisins. */
    static Gris reduire(Gris g, double echelle) {
        if (echelle == 1) {
            return g;
        }
        int l = Math.max(1, (int) Math.round(g.largeur() / echelle)), h = Math.max(1, (int) Math.round(g.hauteur() / echelle));
        int[] points = new int[l * h];
        for (int y = 0; y < h; y++) {
            double v = borner((y + .5) * echelle - .5, g.hauteur() - 1);
            int y0 = (int) v, y1 = Math.min(y0 + 1, g.hauteur() - 1);
            for (int x = 0; x < l; x++) {
                double u = borner((x + .5) * echelle - .5, g.largeur() - 1);
                int x0 = (int) u, x1 = Math.min(x0 + 1, g.largeur() - 1);
                double haut = melange(g, x0, x1, y0, u - x0), bas = melange(g, x0, x1, y1, u - x0);
                points[y * l + x] = (int) Math.round(haut + (bas - haut) * (v - y0));
            }
        }
        return new Gris(l, h, points);
    }

    private static double melange(Gris g, int x0, int x1, int y, double part) {
        int a = g.points()[y * g.largeur() + x0], b = g.points()[y * g.largeur() + x1];
        return a + (b - a) * part;
    }

    private static double borner(double v, double max) {
        return Math.max(0, Math.min(v, max));
    }
}
