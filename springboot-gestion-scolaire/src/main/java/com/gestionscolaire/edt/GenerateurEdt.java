package com.gestionscolaire.edt;

import com.gestionscolaire.model.PlageHoraire;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Place les cours de la semaine (EDT-01). Chaque cours prend la meilleure heure libre ; s'il n'en reste pas, ceux qui le gênent sont déplacés.
 * Plusieurs essais, dans un ordre différent, et le meilleur est gardé. Aucun accès à la base.
 */
final class GenerateurEdt {

    /** Une heure de cours à placer. heures : celles où la classe a cours et où l'enseignant peut venir. salles : dans l'ordre de préférence. */
    record Seance(List<UUID> classes, UUID matiere, UUID enseignant, List<PlageHoraire> heures, List<UUID> salles) {
    }

    /** Cours déjà placé, qui ne bouge pas. */
    record Fixe(List<UUID> classes, UUID matiere, UUID enseignant, UUID salle, PlageHoraire heure) {
    }

    record Place(PlageHoraire heure, UUID salle) {
    }

    private static final int ESSAIS = 12, PROFONDEUR = 3, REPRISES = 4000;

    private final List<Seance> seances;
    private final List<Fixe> fixes;
    private final long limite;
    private Random hasard;
    private Place[] places;
    private int reprises;
    /** Occupations de chaque classe, enseignant et salle : numéro de la séance, ou -1 - n pour un cours fixe. */
    private Map<UUID, Set<Integer>> occupe;

    GenerateurEdt(List<Seance> seances, List<Fixe> fixes, long dureeMaxMillis) {
        this.seances = seances;
        this.fixes = fixes;
        this.limite = System.currentTimeMillis() + dureeMaxMillis;
    }

    /** Une place par séance, dans le même ordre ; null si elle n'a pas pu être placée. */
    Place[] placer() {
        Place[] meilleur = null;
        int manquants = Integer.MAX_VALUE;
        double penalite = Double.MAX_VALUE;
        for (int essai = 0; essai < ESSAIS && (essai == 0 || System.currentTimeMillis() < limite); essai++) {
            essayer(essai);
            int m = (int) java.util.Arrays.stream(places).filter(java.util.Objects::isNull).count();
            double p = penalite();
            if (m < manquants || m == manquants && p < penalite) {
                meilleur = places.clone();
                manquants = m;
                penalite = p;
            }
        }
        return meilleur == null ? new Place[0] : meilleur;
    }

    private void essayer(int graine) {
        hasard = new Random(graine);
        places = new Place[seances.size()];
        reprises = 0;
        occupe = new HashMap<>();
        for (int i = 0; i < fixes.size(); i++) {
            Fixe f = fixes.get(i);
            for (UUID r : ressources(f.classes(), f.enseignant(), f.salle())) {
                occupe.computeIfAbsent(r, k -> new HashSet<>()).add(-1 - i);
            }
        }
        // D'abord ce qui a le moins de choix : un vacataire présent deux matinées, un laboratoire unique.
        Map<UUID, Integer> charge = new HashMap<>();
        seances.forEach(s -> charge.merge(s.enseignant(), 1, Integer::sum));
        List<Integer> ordre = new ArrayList<>();
        double[] priorite = new double[seances.size()];
        for (int i = 0; i < seances.size(); i++) {
            Seance s = seances.get(i);
            priorite[i] = s.heures().size() - charge.get(s.enseignant()) + Math.min(s.salles().size(), 5) * 0.5 - s.classes().size() * 3 + hasard.nextDouble() * (1 + graine);
            ordre.add(i);
        }
        ordre.sort(Comparator.comparingDouble(i -> priorite[i]));
        List<Integer> reste = new ArrayList<>();
        for (int i : ordre) {
            if (!simple(i)) {
                reste.add(i);
            }
        }
        for (int i : reste) {
            if (places[i] == null) {
                deplacer(i, PROFONDEUR, new HashSet<>());
            }
        }
    }

    /** Meilleure heure libre, s'il y en a une. */
    private boolean simple(int i) {
        Seance s = seances.get(i);
        Place choix = null;
        double score = Double.MAX_VALUE;
        for (PlageHoraire heure : s.heures()) {
            if (!genants(s, heure).isEmpty()) {
                continue;
            }
            UUID salle = salleLibre(s, heure);
            if (salle == null) {
                continue;
            }
            double p = penalite(s, heure, i) + hasard.nextDouble();
            if (p < score) {
                score = p;
                choix = new Place(heure, salle);
            }
        }
        if (choix != null) {
            poser(i, choix);
        }
        return choix != null;
    }

    /** Prend une heure occupée si les cours qui la tiennent trouvent place ailleurs. */
    private boolean deplacer(int i, int profondeur, Set<Integer> enCours) {
        if (simple(i)) {
            return true;
        }
        if (profondeur == 0 || ++reprises > REPRISES) {
            return false;
        }
        enCours.add(i);
        Seance s = seances.get(i);
        List<PlageHoraire> heures = new ArrayList<>(s.heures());
        Collections.shuffle(heures, hasard);
        heures.sort(Comparator.comparingInt(h -> genants(s, h).size()));
        for (PlageHoraire heure : heures) {
            Set<Integer> genants = genants(s, heure);
            if (genants.size() > 3 || genants.stream().anyMatch(g -> g < 0 || enCours.contains(g))) {
                continue;
            }
            Place[] avant = places.clone();
            genants.forEach(this::retirer);
            UUID salle = salleLibre(s, heure);
            if (salle != null) {
                poser(i, new Place(heure, salle));
                Set<Integer> suite = new HashSet<>(enCours);
                if (genants.stream().allMatch(g -> places[g] != null || deplacer(g, profondeur - 1, suite))) {
                    enCours.remove(i);
                    return true;
                }
            }
            revenir(avant);
        }
        enCours.remove(i);
        return false;
    }

    private void revenir(Place[] avant) {
        for (int k = 0; k < places.length; k++) {
            if (places[k] != avant[k]) {
                retirer(k);
            }
        }
        for (int k = 0; k < avant.length; k++) {
            if (places[k] == null && avant[k] != null) {
                poser(k, avant[k]);
            }
        }
    }

    private void poser(int i, Place place) {
        places[i] = place;
        Seance s = seances.get(i);
        ressources(s.classes(), s.enseignant(), place.salle()).forEach(r -> occupe.computeIfAbsent(r, k -> new HashSet<>()).add(i));
    }

    private void retirer(int i) {
        if (places[i] != null) {
            Seance s = seances.get(i);
            ressources(s.classes(), s.enseignant(), places[i].salle()).forEach(r -> occupe.get(r).remove(i));
            places[i] = null;
        }
    }

    private static List<UUID> ressources(List<UUID> classes, UUID enseignant, UUID salle) {
        List<UUID> tous = new ArrayList<>(classes);
        tous.add(enseignant);
        tous.add(salle);
        return tous;
    }

    private PlageHoraire heure(int numero) {
        return numero < 0 ? fixes.get(-1 - numero).heure() : places[numero].heure();
    }

    /** Cours de la classe ou de l'enseignant qui tiennent déjà cette heure. */
    private Set<Integer> genants(Seance s, PlageHoraire heure) {
        Set<Integer> genants = new LinkedHashSet<>();
        for (UUID classe : s.classes()) {
            surLHeure(classe, heure, genants);
        }
        surLHeure(s.enseignant(), heure, genants);
        return genants;
    }

    private void surLHeure(UUID ressource, PlageHoraire heure, Set<Integer> vers) {
        for (int n : occupe.getOrDefault(ressource, Set.of())) {
            if (heure(n).chevauche(heure)) {
                vers.add(n);
            }
        }
    }

    private UUID salleLibre(Seance s, PlageHoraire heure) {
        for (UUID salle : s.salles()) {
            if (occupe.getOrDefault(salle, Set.of()).stream().noneMatch(n -> heure(n).chevauche(heure))) {
                return salle;
            }
        }
        return null;
    }

    /** Une matière se répartit sur la semaine, et une classe n'a pas de trou dans sa journée. */
    private double penalite(Seance s, PlageHoraire heure, int moi) {
        double total = 0;
        for (UUID classe : s.classes()) {
            int memeMatiere = 0, avant = 0;
            boolean contigu = false;
            for (int n : occupe.getOrDefault(classe, Set.of())) {
                PlageHoraire autre = heure(n);
                if (n == moi || autre.jour() != heure.jour()) {
                    continue;
                }
                UUID matiere = n < 0 ? fixes.get(-1 - n).matiere() : seances.get(n).matiere();
                if (matiere.equals(s.matiere())) {
                    memeMatiere++;
                    contigu |= autre.fin().equals(heure.debut()) || autre.debut().equals(heure.fin());
                }
                if (autre.debut().isBefore(heure.debut())) {
                    avant++;
                }
            }
            long plusTot = s.heures().stream().filter(h -> h.jour() == heure.jour() && h.debut().isBefore(heure.debut())).count();
            // Deux heures de suite passent ; trois dans la journée, ou deux séparées, beaucoup moins.
            total += memeMatiere == 0 ? 0 : memeMatiere == 1 && contigu ? 6 : 20.0 * memeMatiere;
            total += Math.max(0, plusTot - avant) * 2 + plusTot * 0.3;
        }
        return total;
    }

    private double penalite() {
        double total = 0;
        for (int i = 0; i < places.length; i++) {
            if (places[i] != null) {
                total += penalite(seances.get(i), places[i].heure(), i);
            }
        }
        return total;
    }
}
