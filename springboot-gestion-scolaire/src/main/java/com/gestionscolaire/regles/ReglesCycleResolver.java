package com.gestionscolaire.regles;

import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.model.enums.ProfilEtablissement;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Choisit les règles d'une classe d'après classe -> niveau -> cycle. Dans un groupe scolaire,
 * la 7e A et la 10e A du même établissement reçoivent donc chacune les règles de leur cycle.
 * Refuse de démarrer si un cycle n'a pas d'implémentation (ou en a deux).
 */
@Component
public class ReglesCycleResolver {

    private final Map<Cycle, ReglesCycle> parCycle = new EnumMap<>(Cycle.class);

    public ReglesCycleResolver(List<ReglesCycle> implementations) {
        for (ReglesCycle regles : implementations) {
            if (parCycle.put(regles.cycle(), regles) != null) {
                throw new IllegalStateException("Deux implémentations de ReglesCycle pour le cycle " + regles.cycle());
            }
        }
        for (Cycle cycle : Cycle.values()) {
            if (!parCycle.containsKey(cycle)) {
                throw new IllegalStateException("Aucune implémentation de ReglesCycle pour le cycle " + cycle);
            }
        }
    }

    public ReglesCycle pour(Cycle cycle) {
        if (cycle == null) {
            throw new IllegalArgumentException("Cycle inconnu : impossible de choisir les règles applicables.");
        }
        return parCycle.get(cycle);
    }

    /**
     * Règles de la classe. Une classe sans niveau ou sans cycle connu (impossible en base depuis
     * V56, mais possible dans un objet en cours de construction) reçoit les règles du secondaire,
     * c'est-à-dire le calcul historique sur 20.
     */
    public ReglesCycle pour(Classe classe) {
        if (classe == null || classe.getNiveau() == null || classe.getNiveau().getCycle() == null) {
            return parCycle.get(Cycle.SECONDAIRE);
        }
        return pour(classe.getNiveau());
    }

    /** Règles d'un niveau, avec le barème choisi par l'école ; sans cycle connu, règles du secondaire (même repli que pour une classe). */
    public ReglesCycle pour(com.gestionscolaire.model.Niveau niveau) {
        if (niveau == null || niveau.getCycle() == null) {
            return parCycle.get(Cycle.SECONDAIRE);
        }
        ReglesCycle regles = pour(niveau.getCycle());
        Bareme choisi = niveau.getBareme() == null ? regles.bareme() : niveau.getBareme() == 10 ? Bareme.SUR_10 : Bareme.SUR_20;
        return choisi.equals(regles.bareme()) ? regles : new ReglesAvecBareme(regles, choisi);
    }

    /** Résolveur avec les implémentations du code, pour les tests et les usages hors Spring. */
    public static ReglesCycleResolver parDefaut() {
        return new ReglesCycleResolver(List.of(new ReglesFondamental1(), new ReglesFondamental2(),
                new ReglesSecondaire(), new ReglesUniversite()));
    }

    /**
     * Vocabulaire affiché pour l'établissement entier : celui de son premier cycle (élève/classe
     * pour fondamental, lycée et groupe scolaire ; étudiant/groupe pour l'université).
     */
    public Libelles libellesDe(ProfilEtablissement profil) {
        for (Cycle cycle : Cycle.values()) {
            if (profil.autorise(cycle)) {
                return pour(cycle).libelles();
            }
        }
        throw new IllegalStateException("Profil sans cycle : " + profil);
    }
}
