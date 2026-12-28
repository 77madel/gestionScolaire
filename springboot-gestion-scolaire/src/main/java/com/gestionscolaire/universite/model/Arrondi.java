package com.gestionscolaire.universite.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Arrondi au plus proche, appliqué une seule fois, sur la moyenne finale (RG-EVA-01). */
public enum Arrondi {
    CENTIEME("0.01"), DIXIEME("0.1"), QUART("0.25"), DEMI("0.5");

    private final BigDecimal pas;

    Arrondi(String pas) {
        this.pas = new BigDecimal(pas);
    }

    /** 9,995 donne 10,00 au centième. */
    public BigDecimal appliquer(BigDecimal moyenne) {
        return moyenne == null ? null : moyenne.divide(pas, 0, RoundingMode.HALF_UP).multiply(pas).setScale(2, RoundingMode.HALF_UP);
    }
}
