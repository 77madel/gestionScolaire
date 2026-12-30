package com.gestionscolaire.regles;

import com.gestionscolaire.exception.BaremeHorsCycleException;
import com.gestionscolaire.model.enums.Cycle;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Point d'entrée unique de toutes les règles propres à un cycle. Un service métier ne teste
 * jamais le cycle lui-même (aucun "if (cycle == ...)") : il demande ReglesCycleResolver.pour(classe)
 * et appelle ces méthodes. La règle ArchUnit ArchitectureTest le vérifie.
 *
 * Étape 2 : barème, rang, carte, libellés. Étape 4 : normalisation des notes et conversion des
 * seuils. L'étape 5 ajoutera la décision de fin d'année (DEF, BAC).
 *
 * Arrondi : les seuils sont arrondis au plus proche (HALF_UP) à 2 décimales ; les notes et les moyennes
 * de matière gardent 6 décimales, et seule la moyenne générale est arrondie, selon le nombre de décimales paramétré par l'établissement.
 */
public interface ReglesCycle {

    Cycle cycle();

    Bareme bareme();

    /** Le bulletin de ce cycle affiche-t-il un rang de classe ? */
    boolean utiliseRang();

    ModeleCarte modeleCarte();

    Libelles libelles();

    /** Examen national passé dans la dernière classe du cycle (DEF en 9e, BAC en Terminale), s'il y en a un. */
    default java.util.Optional<com.gestionscolaire.model.enums.ExamenNational> examenFinDeCycle() {
        return java.util.Optional.empty();
    }

    /** Entre-t-on dans ce cycle avec l'attestation du DEF ? */
    default boolean entreeApresDef() {
        return false;
    }

    /** Échelle des seuils et de la note de conduite paramétrés par l'établissement. */
    BigDecimal ECHELLE_PARAMETRAGE = new BigDecimal("20");

    /** Note d'une évaluation ramenée à l'échelle des moyennes du cycle (ex. 7/10 -> 14 sur 20, 7 sur 10). */
    default BigDecimal normaliser(BigDecimal note, BigDecimal baremeEvaluation) {
        return note.multiply(bareme().echelleMoyenne()).divide(baremeEvaluation, 6, RoundingMode.HALF_UP);
    }

    /**
     * Valeur paramétrée sur 20 par l'établissement (seuil de passage, seuils des mentions, note de
     * conduite) exprimée dans l'échelle du cycle : un seuil de 10/20 vaut 5 en 1er cycle sur 10.
     */
    default BigDecimal depuisParametrage(BigDecimal surVingt) {
        if (surVingt == null) {
            return null;
        }
        return surVingt.multiply(bareme().echelleMoyenne()).divide(ECHELLE_PARAMETRAGE, 2, RoundingMode.HALF_UP);
    }

    /** Ce que pèsent la note de classe et la composition dans la moyenne d'une matière. */
    record Poids(BigDecimal classe, BigDecimal composition) {
    }

    /** (note de classe + 2 x composition) / 3, sauf réglage de l'établissement. */
    default Poids poids(com.gestionscolaire.model.Etablissement etablissement) {
        return etablissement == null ? new Poids(BigDecimal.ONE, BigDecimal.valueOf(2))
                : new Poids(etablissement.getBulletinCoefDevoir(), etablissement.getBulletinCoefExamen());
    }

    /** Une évaluation ne peut pas être notée au-delà de la note maximale du cycle. */
    default void verifierBaremeEvaluation(BigDecimal baremeEvaluation) {
        if (baremeEvaluation != null && baremeEvaluation.compareTo(bareme().noteMax()) > 0) {
            throw new BaremeHorsCycleException(bareme().noteMax());
        }
    }
}
