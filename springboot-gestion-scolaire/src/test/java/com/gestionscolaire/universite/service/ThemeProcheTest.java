package com.gestionscolaire.universite.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ThemeProcheTest {

    @Test
    void lesMemesMotsDansUnAutreOrdreSontProches() {
        assertThat(ThemeProche.ressemblance("La gestion des stocks dans les pharmacies de Bamako", "Pharmacie à Bamako : gestion du stock")).isEqualTo(100);
        assertThat(ThemeProche.ressemblance("Gestion des stocks dans les pharmacies de Bamako", "Gestion des stocks dans les pharmacies de Ségou")).isEqualTo(75);
    }

    @Test
    void lesMotsCourantsNeRapprochentPasDeuxThemes() {
        assertThat(ThemeProche.ressemblance("Étude de cas sur la qualité de l'eau", "Étude de cas sur le microcrédit")).isZero();
        assertThat(ThemeProche.ressemblance("de la", "de la")).isZero();
    }
}
