package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.Ue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/** Contrôles de conformité d'une maquette avant sa publication (EF-MAQ-03, EF-MAQ-04). */
final class ControleMaquette {

    private ControleMaquette() {
    }

    /** Crédits obtenus par un étudiant : toutes les UE hors options, plus une UE par groupe d'options. */
    static int credits(Collection<Ue> uesDuSemestre) {
        return totalEtudiant(uesDuSemestre, Ue::getCredits);
    }

    /** Total suivi par un étudiant ; dans un groupe d'options, l'UE la plus élevée est retenue. */
    static int totalEtudiant(Collection<Ue> uesDuSemestre, ToIntFunction<Ue> valeur) {
        int horsOptions = uesDuSemestre.stream().filter(u -> u.getNature() != NatureUe.OPTIONNELLE)
                .mapToInt(valeur).sum();
        int options = groupes(uesDuSemestre).values().stream()
                .mapToInt(groupe -> groupe.stream().mapToInt(valeur).max().orElse(0)).sum();
        return horsOptions + options;
    }

    static List<String> anomalies(int nombreSemestres, int creditsAttendus, List<Ue> ues, List<Ec> ecs) {
        List<String> anomalies = new ArrayList<>();
        Map<UUID, Long> ecsParUe = ecs.stream().collect(Collectors.groupingBy(Ec::getUeId, Collectors.counting()));
        for (int numero = 1; numero <= nombreSemestres; numero++) {
            int semestre = numero;
            List<Ue> duSemestre = ues.stream().filter(u -> u.getSemestre() == semestre).toList();
            int credits = credits(duSemestre);
            if (credits != creditsAttendus) {
                anomalies.add("Semestre " + semestre + " : " + credits + " crédits au lieu de " + creditsAttendus + ".");
            }
            groupes(duSemestre).forEach((nom, groupe) -> {
                if (groupe.size() < 2) {
                    anomalies.add("Semestre " + semestre + " : le groupe d'options « " + nom
                            + " » doit proposer au moins deux UE.");
                }
                if (groupe.stream().map(Ue::getCredits).distinct().count() > 1) {
                    anomalies.add("Semestre " + semestre + " : les UE du groupe d'options « " + nom
                            + " » doivent avoir le même nombre de crédits.");
                }
            });
        }
        for (Ue ue : ues) {
            if (ue.getSemestre() > nombreSemestres) {
                anomalies.add("UE " + ue.getCode() + " : le semestre " + ue.getSemestre()
                        + " n'existe pas dans cette formation.");
            }
            if (!ecsParUe.containsKey(ue.getId())) {
                anomalies.add("UE " + ue.getCode() + " : ajoutez au moins un EC.");
            }
        }
        return anomalies;
    }

    private static Map<String, List<Ue>> groupes(Collection<Ue> ues) {
        return ues.stream().filter(u -> u.getNature() == NatureUe.OPTIONNELLE)
                .collect(Collectors.groupingBy(Ue::getGroupeOption,
                        () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER), Collectors.toList()));
    }
}
