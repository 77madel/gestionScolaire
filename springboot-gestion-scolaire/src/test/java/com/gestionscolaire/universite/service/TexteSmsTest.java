package com.gestionscolaire.universite.service;

import com.gestionscolaire.util.Telephone;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TexteSmsTest {

    @Test
    void unTexteFrancaisTientDansUnSms() {
        String sms = TexteSms.adapter("« Fête » : n’oubliez pas l’être cher, ça compte… cœur – été à midi  \n\n  Fin");
        assertThat(sms).isEqualTo("\"Fete\" : n'oubliez pas l'etre cher, ca compte... coeur - été à midi\nFin");
        assertThat(TexteSms.segments(sms)).isEqualTo(1);
    }

    @Test
    void lesSmsSeComptentCommeChezLOperateur() {
        assertThat(TexteSms.segments("a".repeat(160))).isEqualTo(1);
        assertThat(TexteSms.segments("a".repeat(161))).isEqualTo(2);
        assertThat(TexteSms.segments("a".repeat(306))).isEqualTo(2);
        assertThat(TexteSms.segments("a".repeat(307))).isEqualTo(3);
        assertThat(TexteSms.segments("€".repeat(80))).isEqualTo(1);
        assertThat(TexteSms.segments("€".repeat(81))).isEqualTo(2);
        // Une lettre du bambara n'a pas d'équivalent : 70 caractères par SMS.
        assertThat(TexteSms.adapter("Ɲɛ")).isEqualTo("Ɲɛ");
        assertThat(TexteSms.segments("ɛ" + "a".repeat(70))).isEqualTo(2);
        assertThat(TexteSms.couper("a".repeat(700))).hasSize(TexteSms.MAX).endsWith("...");
    }

    @Test
    void lIndicatifDuPaysEstAjoute() {
        assertThat(Telephone.international("70 12 34 56")).isEqualTo("+22370123456");
        assertThat(Telephone.international("0033612345678")).isEqualTo("+33612345678");
    }
}
