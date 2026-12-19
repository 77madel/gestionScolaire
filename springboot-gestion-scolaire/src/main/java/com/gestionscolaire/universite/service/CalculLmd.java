package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.ParametresLmd;
import com.gestionscolaire.universite.model.RegleRattrapage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Calculs LMD d'un semestre pour un étudiant, sans accès à la base :
 * <ul>
 *   <li>moyenne d'UE = moyenne des ECUE pondérée par leurs coefficients (2 décimales, arrondi au plus proche) ;</li>
 *   <li>UE acquise si sa moyenne atteint le seuil (10/20 par défaut) : ses crédits sont acquis ;</li>
 *   <li>compensation (si activée) : semestre validé si sa moyenne, pondérée par les crédits, atteint
 *       le seuil, même avec une UE sous le seuil ; tous les crédits du semestre sont alors acquis ;</li>
 *   <li>capitalisation : une UE acquise une année précédente le reste, avec sa moyenne ;</li>
 *   <li>rattrapage : ouvert si le semestre n'est pas validé après la session normale, pour les UE
 *       non acquises ; la note retenue suit la règle de l'établissement (meilleure note par défaut).</li>
 * </ul>
 */
public final class CalculLmd {

    private CalculLmd() {
    }

    public record EcueCalcul(UUID id, String libelle, BigDecimal coefficient, BigDecimal noteNormale, BigDecimal noteRattrapage) {
    }

    /** moyenneCapitalisee : moyenne de l'UE acquise une année précédente, sinon null. */
    public record UeCalcul(UUID id, String code, String libelle, int credits, List<EcueCalcul> ecues,
                           BigDecimal moyenneCapitalisee) {
    }

    public record ResultatEcue(UUID ecueId, String libelle, BigDecimal coefficient, BigDecimal noteNormale,
                               BigDecimal noteRattrapage, BigDecimal noteRetenue) {
    }

    /**
     * acquise : UE validée seule (moyenne au seuil ou capitalisée) ; parCompensation : crédits obtenus
     * grâce à la compensation du semestre.
     */
    public record ResultatUe(UUID ueId, String code, String libelle, int credits, BigDecimal moyenne, boolean acquise,
                             boolean capitalisee, boolean parCompensation, List<ResultatEcue> ecues) {
        public int creditsAcquis() {
            return acquise || parCompensation ? credits : 0;
        }
    }

    public record ResultatSemestre(BigDecimal moyenne, int creditsTotal, int creditsAcquis, boolean complet, boolean valide,
                                   boolean parCompensation, boolean rattrapageOuvert, List<String> uesARattraper,
                                   List<ResultatUe> ues) {
    }

    public static ResultatSemestre semestre(List<UeCalcul> ues, ParametresLmd parametres) {
        ResultatSemestre apresNormale = calculer(ues, parametres, false);
        ResultatSemestre definitif = calculer(ues, parametres, true);
        boolean rattrapageOuvert = apresNormale.complet() && !apresNormale.valide();
        List<String> aRattraper = rattrapageOuvert
                ? apresNormale.ues().stream().filter(u -> !u.acquise()).map(ResultatUe::code).toList()
                : List.of();
        return new ResultatSemestre(definitif.moyenne(), definitif.creditsTotal(), definitif.creditsAcquis(),
                definitif.complet(), definitif.valide(), definitif.parCompensation(), rattrapageOuvert, aRattraper,
                definitif.ues());
    }

    private static ResultatSemestre calculer(List<UeCalcul> ues, ParametresLmd parametres, boolean avecRattrapage) {
        BigDecimal seuil = parametres.getSeuilValidation();
        List<ResultatUe> resultats = new ArrayList<>();
        for (UeCalcul ue : ues) {
            resultats.add(ue(ue, parametres, avecRattrapage));
        }
        int creditsTotal = ues.stream().mapToInt(UeCalcul::credits).sum();
        boolean complet = !resultats.isEmpty() && resultats.stream().allMatch(u -> u.moyenne() != null);
        BigDecimal moyenne = null;
        if (complet) {
            BigDecimal somme = BigDecimal.ZERO;
            for (ResultatUe u : resultats) {
                somme = somme.add(u.moyenne().multiply(BigDecimal.valueOf(u.credits())));
            }
            moyenne = creditsTotal == 0 ? null : arrondi(somme.divide(BigDecimal.valueOf(creditsTotal), 6, RoundingMode.HALF_UP));
        }
        boolean toutesAcquises = resultats.stream().allMatch(ResultatUe::acquise);
        boolean valide = complet && (toutesAcquises
                || (Boolean.TRUE.equals(parametres.getCompensation()) && moyenne != null && moyenne.compareTo(seuil) >= 0));
        boolean parCompensation = valide && !toutesAcquises;
        if (parCompensation) {
            resultats = resultats.stream()
                    .map(u -> u.acquise() ? u : new ResultatUe(u.ueId(), u.code(), u.libelle(), u.credits(), u.moyenne(),
                            false, false, true, u.ecues()))
                    .toList();
        }
        int creditsAcquis = resultats.stream().mapToInt(ResultatUe::creditsAcquis).sum();
        return new ResultatSemestre(moyenne, creditsTotal, creditsAcquis, complet, valide, parCompensation, false,
                List.of(), resultats);
    }

    private static ResultatUe ue(UeCalcul ue, ParametresLmd parametres, boolean avecRattrapage) {
        List<ResultatEcue> ecues = new ArrayList<>();
        BigDecimal somme = BigDecimal.ZERO;
        BigDecimal coefficients = BigDecimal.ZERO;
        boolean complete = !ue.ecues().isEmpty();
        for (EcueCalcul e : ue.ecues()) {
            BigDecimal retenue = noteRetenue(e, parametres.getRegleRattrapage(), avecRattrapage);
            ecues.add(new ResultatEcue(e.id(), e.libelle(), e.coefficient(), e.noteNormale(), e.noteRattrapage(), retenue));
            if (retenue == null) {
                complete = false;
            } else {
                somme = somme.add(retenue.multiply(e.coefficient()));
                coefficients = coefficients.add(e.coefficient());
            }
        }
        if (ue.moyenneCapitalisee() != null) {
            return new ResultatUe(ue.id(), ue.code(), ue.libelle(), ue.credits(), ue.moyenneCapitalisee(), true, true, false, ecues);
        }
        BigDecimal moyenne = complete && coefficients.signum() > 0
                ? arrondi(somme.divide(coefficients, 6, RoundingMode.HALF_UP)) : null;
        boolean acquise = moyenne != null && moyenne.compareTo(parametres.getSeuilValidation()) >= 0;
        return new ResultatUe(ue.id(), ue.code(), ue.libelle(), ue.credits(), moyenne, acquise, false, false, ecues);
    }

    static BigDecimal noteRetenue(EcueCalcul e, RegleRattrapage regle, boolean avecRattrapage) {
        if (!avecRattrapage || e.noteRattrapage() == null) {
            return e.noteNormale();
        }
        if (regle == RegleRattrapage.NOTE_RATTRAPAGE || e.noteNormale() == null) {
            return e.noteRattrapage();
        }
        return e.noteNormale().max(e.noteRattrapage());
    }

    /** Décision de fin d'année d'un niveau (ses deux semestres) à partir des crédits. */
    public enum DecisionLmd {
        ADMIS, ADMIS_CONDITIONNEL, AJOURNE, EN_ATTENTE
    }

    public static DecisionLmd decisionAnnuelle(List<ResultatSemestre> semestres, ParametresLmd parametres) {
        if (semestres.isEmpty() || semestres.stream().anyMatch(s -> !s.complet())) {
            return DecisionLmd.EN_ATTENTE;
        }
        int total = semestres.stream().mapToInt(ResultatSemestre::creditsTotal).sum();
        int acquis = semestres.stream().mapToInt(ResultatSemestre::creditsAcquis).sum();
        int dette = total - acquis;
        if (dette == 0) {
            return DecisionLmd.ADMIS;
        }
        return dette <= parametres.getDetteCreditsMax() ? DecisionLmd.ADMIS_CONDITIONNEL : DecisionLmd.AJOURNE;
    }

    private static BigDecimal arrondi(BigDecimal valeur) {
        return valeur.setScale(2, RoundingMode.HALF_UP);
    }
}
