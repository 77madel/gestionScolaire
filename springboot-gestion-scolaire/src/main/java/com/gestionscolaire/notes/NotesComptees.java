package com.gestionscolaire.notes;

import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Evaluation;
import com.gestionscolaire.model.Note;
import com.gestionscolaire.model.enums.StatutNote;
import com.gestionscolaire.model.enums.TypeEvaluation;
import com.gestionscolaire.regles.Moyennes;
import com.gestionscolaire.regles.Moyennes.ValeurPonderee;
import com.gestionscolaire.regles.ReglesCycle;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Ce qui compte dans la moyenne d'une matière : les épreuves notées, et le zéro d'une absence non justifiée si l'école l'a choisi (NOT-11). */
public final class NotesComptees {

    private NotesComptees() {
    }

    public static Moyennes.Parties reunir(Collection<Note> notes, ReglesCycle regles, Etablissement ecole, boolean zeroSansJustificatif) {
        List<ValeurPonderee> classe = new ArrayList<>(), compositions = new ArrayList<>();
        for (Note n : notes) {
            Evaluation e = n.getEvaluation();
            BigDecimal valeur = n.getStatut() == StatutNote.NOTE ? n.getValeur() : zeroSansJustificatif && n.getStatut() == StatutNote.ABSENT_NON_JUSTIFIE ? BigDecimal.ZERO : null;
            if (valeur != null) {
                (estComposition(e) ? compositions : classe).add(new ValeurPonderee(regles.normaliser(valeur, e.getBareme()), e.getCoefficient()));
            }
        }
        return Moyennes.parties(classe, compositions, regles.poids(ecole));
    }

    public static boolean estComposition(Evaluation e) {
        return e.getTypeEvaluation() == TypeEvaluation.COMPOSITION || e.getTypeEvaluation() == TypeEvaluation.EXAMEN;
    }
}
