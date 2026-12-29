package com.gestionscolaire.classes;

import com.gestionscolaire.dto.ClassesDtos.Etendue;
import com.gestionscolaire.dto.ClassesDtos.Fratries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Répartit des élèves entre les classes d'un niveau : même taille, autant de filles, de redoublants et le même niveau scolaire partout (CLS-02).
 * Part d'une première répartition, puis déplace ou échange des élèves tant que l'ensemble s'améliore. Aucun accès à la base.
 */
final class Repartiteur {

    /** moyenne vide : inconnue. fratrie 0 : seul de sa famille. classe : rang de sa classe actuelle. */
    record Candidat(boolean fille, boolean redoublant, Double moyenne, int fratrie, int classe) {
    }

    private static final double TAILLE = 10, PARITE = 4, REDOUBLANTS = 5, NIVEAU = 3, DEPASSEMENT = 1000, FRATRIE = 40, CHANGEMENT = 6;
    private static final int TOURS = 2000;

    private final List<Candidat> eleves;
    private final int[] maximums;
    private final boolean garder;
    private final Fratries fratries;
    private final int[] choix;
    /** Par classe : nombre, filles, redoublants, somme des écarts à la moyenne générale. */
    private final double[][] sommes;
    private final double[] cibles, ecarts;
    private final double partFilles, partRedoublants;
    private final Map<Integer, List<Integer>> familles = new HashMap<>();

    Repartiteur(List<Candidat> eleves, int[] maximums, Etendue etendue, Fratries fratries) {
        this.eleves = eleves;
        this.maximums = maximums;
        this.garder = etendue == Etendue.MINIMUM;
        this.fratries = fratries;
        this.choix = new int[eleves.size()];
        this.sommes = new double[maximums.length][4];
        double places = Math.max(1, IntStream.of(maximums).sum()), n = Math.max(1, eleves.size());
        this.cibles = IntStream.of(maximums).mapToDouble(m -> eleves.size() * m / places).toArray();
        this.partFilles = eleves.stream().filter(Candidat::fille).count() / n;
        this.partRedoublants = eleves.stream().filter(Candidat::redoublant).count() / n;
        double generale = eleves.stream().filter(e -> e.moyenne() != null).mapToDouble(Candidat::moyenne).average().orElse(10);
        this.ecarts = eleves.stream().mapToDouble(e -> e.moyenne() == null ? 0 : e.moyenne() - generale).toArray();
        for (int i = 0; i < eleves.size(); i++) {
            if (eleves.get(i).fratrie() > 0) {
                familles.computeIfAbsent(eleves.get(i).fratrie(), k -> new ArrayList<>()).add(i);
            }
        }
    }

    /** Rang de la classe proposée pour chaque élève. */
    int[] repartir() {
        if (garder) {
            for (int i = 0; i < choix.length; i++) {
                poser(i, eleves.get(i).classe());
            }
        } else {
            distribuer();
        }
        ameliorer();
        return choix;
    }

    /** Du plus fort au plus faible, filles et garçons à part, dans la classe la plus loin de sa taille voulue. */
    private void distribuer() {
        List<Integer> ordre = new ArrayList<>(IntStream.range(0, eleves.size()).boxed().toList());
        ordre.sort(Comparator.comparing((Integer i) -> eleves.get(i).redoublant()).thenComparing(i -> eleves.get(i).fille()).thenComparing(i -> -ecarts[i]));
        for (int i : ordre) {
            int meilleure = 0;
            for (int c = 1; c < maximums.length; c++) {
                if (sommes[c][0] / Math.max(cibles[c], 0.1) < sommes[meilleure][0] / Math.max(cibles[meilleure], 0.1)) {
                    meilleure = c;
                }
            }
            poser(i, meilleure);
        }
    }

    private void ameliorer() {
        for (int tour = 0; tour < TOURS; tour++) {
            double gain = 1e-6;
            int qui = -1, avec = -1, vers = -1;
            for (int i = 0; i < choix.length; i++) {
                int de = choix[i];
                for (int c = 0; c < maximums.length; c++) {
                    if (c != de) {
                        double g = gain(i, -1, de, c);
                        if (g > gain) {
                            gain = g;
                            qui = i;
                            avec = -1;
                            vers = c;
                        }
                    }
                }
                for (int j = i + 1; j < choix.length; j++) {
                    // Échanger deux frères ne change rien à l'ensemble.
                    if (choix[j] != de && (eleves.get(i).fratrie() == 0 || eleves.get(i).fratrie() != eleves.get(j).fratrie())) {
                        double g = gain(i, j, de, choix[j]);
                        if (g > gain) {
                            gain = g;
                            qui = i;
                            avec = j;
                            vers = choix[j];
                        }
                    }
                }
            }
            if (qui < 0) {
                return;
            }
            int de = choix[qui];
            deplacer(qui, vers);
            if (avec >= 0) {
                deplacer(avec, de);
            }
        }
    }

    /** Ce que l'ensemble gagne si i passe de « de » à « vers », et j en sens inverse s'il y en a un. */
    private double gain(int i, int j, int de, int vers) {
        double avant = cout(de, sommes[de]) + cout(vers, sommes[vers]) + personnel(i, de) + (j < 0 ? 0 : personnel(j, vers));
        double[] a = sommes[de].clone(), b = sommes[vers].clone();
        ajouter(a, i, -1);
        ajouter(b, i, 1);
        if (j >= 0) {
            ajouter(b, j, -1);
            ajouter(a, j, 1);
        }
        return avant - cout(de, a) - cout(vers, b) - personnel(i, vers) - (j < 0 ? 0 : personnel(j, de));
    }

    private double cout(int classe, double[] s) {
        double taille = s[0] - cibles[classe], filles = s[1] - s[0] * partFilles, redoublants = s[2] - s[0] * partRedoublants, trop = Math.max(0, s[0] - maximums[classe]);
        // L'écart de niveau se lit sur la moyenne de la classe : dix élèves à un point de plus comptent comme une classe un peu plus forte.
        double niveau = s[0] == 0 ? 0 : s[3] * s[3] / s[0];
        return TAILLE * taille * taille + PARITE * filles * filles + REDOUBLANTS * redoublants * redoublants + NIVEAU * niveau + DEPASSEMENT * trop;
    }

    private double personnel(int i, int classe) {
        Candidat e = eleves.get(i);
        double total = garder && classe != e.classe() ? CHANGEMENT : 0;
        if (fratries != Fratries.INDIFFERENT && e.fratrie() > 0) {
            for (int f : familles.get(e.fratrie())) {
                total += f != i && (choix[f] == classe) != (fratries == Fratries.ENSEMBLE) ? FRATRIE : 0;
            }
        }
        return total;
    }

    private void poser(int i, int classe) {
        choix[i] = classe;
        ajouter(sommes[classe], i, 1);
    }

    private void deplacer(int i, int classe) {
        ajouter(sommes[choix[i]], i, -1);
        poser(i, classe);
    }

    private void ajouter(double[] s, int i, int signe) {
        Candidat e = eleves.get(i);
        s[0] += signe;
        s[1] += e.fille() ? signe : 0;
        s[2] += e.redoublant() ? signe : 0;
        s[3] += signe * ecarts[i];
    }
}
