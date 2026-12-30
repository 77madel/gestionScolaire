package com.gestionscolaire.frais;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Écriture des sommes et des dates dans les messages et les documents. */
public final class Francs {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private Francs() {
    }

    /** « 15 000 », avec une espace que toutes les polices et tous les téléphones savent écrire. */
    public static String nombre(BigDecimal montant) {
        DecimalFormatSymbols signes = new DecimalFormatSymbols(Locale.FRANCE);
        signes.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0.##", signes).format(montant);
    }

    public static String ecrire(BigDecimal montant) {
        return nombre(montant) + " FCFA";
    }
}
