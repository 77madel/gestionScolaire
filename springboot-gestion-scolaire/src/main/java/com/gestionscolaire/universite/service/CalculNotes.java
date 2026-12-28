package com.gestionscolaire.universite.service;

import com.gestionscolaire.universite.model.AbsenceJustifiee;
import com.gestionscolaire.universite.model.EtatNote;
import com.gestionscolaire.universite.model.NoteRetenue;
import com.gestionscolaire.universite.model.RattrapageRemplace;
import com.gestionscolaire.universite.model.ReglesEvaluation;
import com.gestionscolaire.universite.model.TypeEvaluation;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Moyennes d'EC, d'UE et de semestre selon les règles de la maquette (RG-EVA-01 à 09). Aucun accès à la base : les
 * mêmes notes et les mêmes règles donnent toujours le même résultat. Les calculs intermédiaires ne sont pas arrondis.
 */
final class CalculNotes {

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final BigDecimal VINGT = BigDecimal.valueOf(20);

    private CalculNotes() {
    }

    // --- Ce que l'étudiant a obtenu ---

    /** etat absent : la case est vide. poids absent pour un rattrapage. */
    record Epreuve(TypeEvaluation type, Integer poids, BigDecimal bareme, EtatNote etat, BigDecimal valeur) {

        /** Note sur 20 ; ne pas avoir composé sans raison, ou ne pas avoir rendu sa copie, vaut zéro. */
        BigDecimal surVingt() {
            return etat == EtatNote.NOTE ? valeur.multiply(VINGT).divide(bareme, PRECISION) : BigDecimal.ZERO;
        }
    }

    /** rattrapage absent : pas d'épreuve, ou l'étudiant n'y est pas noté. */
    record NotesEc(UUID id, String code, String intitule, BigDecimal coefficient, int poidsControleContinu, List<Epreuve> epreuves, Epreuve rattrapage) {
    }

    /** Moyenne d'une UE reconnue par une décision ; absente, l'UE ne compte pas dans la moyenne du semestre. */
    record Reconnaissance(BigDecimal moyenne) {
    }

    /** points et pointsRattrapage : points de jury de chaque session, ajoutés à la moyenne de l'UE. reconnaissance : absente si l'étudiant suit l'UE. */
    record NotesUe(UUID id, String code, String intitule, int credits, List<NotesEc> ecs, BigDecimal points, BigDecimal pointsRattrapage, Reconnaissance reconnaissance) {

        NotesUe(UUID id, String code, String intitule, int credits, List<NotesEc> ecs, BigDecimal points, BigDecimal pointsRattrapage) {
            this(id, code, intitule, credits, ecs, points, pointsRattrapage, null);
        }

        NotesUe(UUID id, String code, String intitule, int credits, List<NotesEc> ecs) {
            this(id, code, intitule, credits, ecs, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    // --- Ce que donnent les règles ---

    /** A_REMPLACER : une absence justifiée attend une autre épreuve ou le rattrapage. */
    enum EtatEc {
        INCOMPLET, A_REMPLACER, REUSSI, NON_REUSSI, ELIMINATOIRE
    }

    enum EtatUe {
        INCOMPLETE, NON_VALIDEE, VALIDEE, COMPENSEE, RECONNUE;

        boolean acquise() {
            return this == VALIDEE || this == COMPENSEE || this == RECONNUE;
        }
    }

    /** moyenne : non arrondie, absente si elle ne peut pas être calculée. */
    record ResultatEc(NotesEc notes, BigDecimal moyenne, EtatEc etat) {
    }

    record ResultatUe(NotesUe notes, BigDecimal moyenne, EtatUe etat, List<ResultatEc> ecs) {
    }

    record ResultatSemestre(BigDecimal moyenne, int creditsAcquis, int credits, List<ResultatUe> ues) {
    }

    /** Résultat avant le rattrapage (session 1) ou en tenant compte de lui (session 2) : une UE acquise l'est pour de bon (RG-EVA-05). */
    static ResultatSemestre semestre(List<NotesUe> ues, ReglesEvaluation regles, int session) {
        List<ResultatUe> premiere = compenser(ues.stream().map(ue -> ue(ue, regles, List.of(), ue.points())).toList(), regles);
        List<ResultatUe> resultats = session == 1 ? premiere
                : compenser(premiere.stream().map(r -> r.etat().acquise() ? r : ue(r.notes(), regles, aRepasser(r, regles), r.notes().pointsRattrapage())).toList(), regles);
        return new ResultatSemestre(moyenneSemestre(resultats),
                resultats.stream().filter(r -> r.etat().acquise()).mapToInt(r -> r.notes().credits()).sum(),
                ues.stream().mapToInt(NotesUe::credits).sum(), resultats);
    }

    /** EC d'une UE non validée que l'étudiant repasse : tous, ou seulement ceux qu'il n'a pas réussis (RG-EVA-08). */
    static List<UUID> aRepasser(ResultatUe ue, ReglesEvaluation regles) {
        if (ue.etat() != EtatUe.NON_VALIDEE) {
            return List.of();
        }
        List<UUID> echoues = ue.ecs().stream().filter(e -> e.etat() != EtatEc.REUSSI).map(e -> e.notes().id()).toList();
        return regles.isEcConserves() && !echoues.isEmpty() ? echoues : ue.ecs().stream().map(e -> e.notes().id()).toList();
    }

    private static ResultatUe ue(NotesUe ue, ReglesEvaluation regles, List<UUID> repasses, BigDecimal points) {
        if (ue.reconnaissance() != null) {
            return new ResultatUe(ue, ue.reconnaissance().moyenne(), EtatUe.RECONNUE, List.of());
        }
        List<ResultatEc> ecs = ue.ecs().stream().map(ec -> ec(ec, regles, repasses.contains(ec.id()))).toList();
        if (ecs.isEmpty() || ecs.stream().anyMatch(e -> e.etat() == EtatEc.INCOMPLET)) {
            return new ResultatUe(ue, null, EtatUe.INCOMPLETE, ecs);
        }
        if (ecs.stream().anyMatch(e -> e.moyenne() == null)) {
            return new ResultatUe(ue, null, EtatUe.NON_VALIDEE, ecs);
        }
        BigDecimal moyenne = ponderer(ecs.stream().map(e -> new Terme(e.moyenne(), e.notes().coefficient())).toList()).add(points).min(VINGT);
        boolean validee = atteint(moyenne, regles.getSeuilValidation(), regles) && ecs.stream().noneMatch(e -> e.etat() == EtatEc.ELIMINATOIRE)
                && (regles.isCompensationDansUe() || ecs.stream().allMatch(e -> e.etat() == EtatEc.REUSSI));
        return new ResultatUe(ue, moyenne, validee ? EtatUe.VALIDEE : EtatUe.NON_VALIDEE, ecs);
    }

    /** Compensation entre les UE du semestre, si la maquette la prévoit (RG-EVA-07). */
    private static List<ResultatUe> compenser(List<ResultatUe> ues, ReglesEvaluation regles) {
        BigDecimal moyenne = regles.isCompensationEntreUe() ? moyenneSemestre(ues) : null;
        if (moyenne == null || !atteint(moyenne, regles.getSeuilValidation(), regles)) {
            return ues;
        }
        return ues.stream().map(r -> r.etat() == EtatUe.NON_VALIDEE && r.ecs().stream().noneMatch(e -> e.etat() == EtatEc.ELIMINATOIRE)
                && (regles.getMoyenneUeMinimum() == null || atteint(r.moyenne(), regles.getMoyenneUeMinimum(), regles))
                ? new ResultatUe(r.notes(), r.moyenne(), EtatUe.COMPENSEE, r.ecs()) : r).toList();
    }

    /** Moyenne des UE pondérée par leurs crédits ; absente tant qu'une UE suivie n'en a pas. */
    private static BigDecimal moyenneSemestre(List<ResultatUe> ues) {
        List<ResultatUe> comptees = ues.stream().filter(r -> r.moyenne() != null || r.etat() != EtatUe.RECONNUE).toList();
        return comptees.isEmpty() || comptees.stream().anyMatch(r -> r.moyenne() == null) ? null
                : ponderer(comptees.stream().map(r -> new Terme(r.moyenne(), BigDecimal.valueOf(r.notes().credits()))).toList());
    }

    // --- EC ---

    private static ResultatEc ec(NotesEc ec, ReglesEvaluation regles, boolean repasse) {
        Part controle = part(ec, true, regles);
        Part examen = part(ec, false, regles);
        BigDecimal moyenne = null;
        EtatEc etat = null;
        if (controle.etat == EtatPart.INCOMPLETE || examen.etat == EtatPart.INCOMPLETE) {
            etat = EtatEc.INCOMPLET;
        } else if (controle.etat == EtatPart.A_REMPLACER || examen.etat == EtatPart.A_REMPLACER) {
            etat = EtatEc.A_REMPLACER;
        } else {
            moyenne = reunir(controle, examen);
        }
        Epreuve rattrapage = repasse ? ec.rattrapage() : null;
        if (etat != EtatEc.INCOMPLET && rattrapage != null && rattrapage.etat() != null && rattrapage.etat() != EtatNote.ABSENT_JUSTIFIE) {
            BigDecimal nouvelle = regles.getRattrapageRemplace() == RattrapageRemplace.EXAMEN && controle.etat == EtatPart.COMPLETE && examen.etat != EtatPart.SANS_OBJET
                    ? reunir(controle, new Part(EtatPart.COMPLETE, rattrapage.surVingt(), examen.poids)) : rattrapage.surVingt();
            moyenne = moyenne != null && regles.getNoteRetenue() == NoteRetenue.MEILLEURE ? moyenne.max(nouvelle) : nouvelle;
        }
        return new ResultatEc(ec, moyenne, moyenne == null ? etat : etat(moyenne, regles));
    }

    private static EtatEc etat(BigDecimal moyenne, ReglesEvaluation regles) {
        BigDecimal affichee = auCentieme(moyenne);
        if (regles.getNoteEliminatoire() != null && affichee.compareTo(regles.getNoteEliminatoire()) < 0) {
            return EtatEc.ELIMINATOIRE;
        }
        return affichee.compareTo(regles.getSeuilValidation()) >= 0 ? EtatEc.REUSSI : EtatEc.NON_REUSSI;
    }

    private enum EtatPart {
        /** Ne compte pas : poids nul, ou contrôles tous neutralisés par une absence justifiée. */
        SANS_OBJET, INCOMPLETE, A_REMPLACER, COMPLETE
    }

    /** Contrôle continu ou examen d'un EC. */
    private record Part(EtatPart etat, BigDecimal moyenne, int poids) {
    }

    private static Part part(NotesEc ec, boolean controleContinu, ReglesEvaluation regles) {
        int poids = controleContinu ? ec.poidsControleContinu() : 100 - ec.poidsControleContinu();
        if (poids == 0) {
            return new Part(EtatPart.SANS_OBJET, null, 0);
        }
        List<Epreuve> epreuves = ec.epreuves().stream().filter(e -> e.type().isControleContinu() == controleContinu).toList();
        if (epreuves.stream().mapToInt(Epreuve::poids).sum() != 100 || epreuves.stream().anyMatch(e -> e.etat() == null)) {
            return new Part(EtatPart.INCOMPLETE, null, poids);
        }
        List<Terme> comptees = new ArrayList<>();
        for (Epreuve e : epreuves) {
            if (e.etat() != EtatNote.ABSENT_JUSTIFIE) {
                comptees.add(new Terme(e.surVingt(), BigDecimal.valueOf(e.poids())));
            } else if (!controleContinu || regles.getAbsenceJustifiee() == AbsenceJustifiee.A_REMPLACER) {
                return new Part(EtatPart.A_REMPLACER, null, poids);
            }
        }
        if (comptees.isEmpty()) {
            // Sans examen, il ne reste aucune note : l'épreuve doit être remplacée.
            return new Part(poids == 100 ? EtatPart.A_REMPLACER : EtatPart.SANS_OBJET, null, poids);
        }
        return new Part(EtatPart.COMPLETE, ponderer(comptees), poids);
    }

    private static BigDecimal reunir(Part controle, Part examen) {
        return ponderer(Stream.of(controle, examen).filter(p -> p.etat == EtatPart.COMPLETE)
                .map(p -> new Terme(p.moyenne, BigDecimal.valueOf(p.poids))).toList());
    }

    // --- Nombres ---

    private record Terme(BigDecimal valeur, BigDecimal poids) {
    }

    private static BigDecimal ponderer(List<Terme> termes) {
        BigDecimal somme = termes.stream().map(t -> t.valeur().multiply(t.poids())).reduce(BigDecimal.ZERO, BigDecimal::add);
        return somme.divide(termes.stream().map(Terme::poids).reduce(BigDecimal.ZERO, BigDecimal::add), PRECISION);
    }

    /** Le seuil se compare à la moyenne telle qu'elle est affichée. */
    private static boolean atteint(BigDecimal moyenne, BigDecimal seuil, ReglesEvaluation regles) {
        return regles.getArrondi().appliquer(moyenne).compareTo(seuil) >= 0;
    }

    /** Affichage d'une moyenne d'EC, qui n'est qu'une étape du calcul. */
    static BigDecimal auCentieme(BigDecimal moyenne) {
        return moyenne == null ? null : moyenne.setScale(2, RoundingMode.HALF_UP);
    }
}
