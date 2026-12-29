package com.gestionscolaire.bulletins;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Tout ce qui est écrit sur un bulletin. Figé à la publication : changer un nom ou un réglage plus tard ne le modifie pas. */
record ContenuBulletin(List<String> enTete, String ecole, String adresse, String annee, String periode, String eleve, String matricule, String naissance, String classe, int bareme,
                       boolean rangs, List<Ligne> lignes, String totalPoints, String totalCoefficients, String moyenne, String rang, String moyenneClasse, String moyenneMax, String moyenneMin,
                       String moyenneAnnuelle, String heuresAbsence, String retards, String assiduite, String mention, String appreciation, String decision, String professeurPrincipal,
                       String lieuEtDate, String signataire, String fonction, int version) {

    static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Une matière ou la conduite ; « - » pour ce qui n'est pas noté. */
    record Ligne(String matiere, String enseignant, String classe, String composition, String moyenne, String coefficient, String total, String rang, String appreciation) {
    }

    static String nombre(BigDecimal n) {
        return n == null ? "-" : n.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    static String court(BigDecimal n) {
        return n == null ? "-" : n.stripTrailingZeros().scale() <= 0 ? n.toBigInteger().toString() : n.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    static String rang(Integer rang) {
        return rang == null ? "-" : rang == 1 ? "1er" : rang + "e";
    }
}
