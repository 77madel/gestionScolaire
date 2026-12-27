package com.gestionscolaire.universite.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("universite")
class CodeTemporaireTest {

    /** Clé et résultats publiés dans la RFC 6238, annexe B (six derniers chiffres). */
    private static final byte[] CLE = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void lesCodesSontCeuxDeLaNorme() {
        assertThat(CodeTemporaire.code(CLE, CodeTemporaire.pas(59))).isEqualTo("287082");
        assertThat(CodeTemporaire.code(CLE, CodeTemporaire.pas(1111111109))).isEqualTo("081804");
        assertThat(CodeTemporaire.code(CLE, CodeTemporaire.pas(2000000000))).isEqualTo("279037");
        assertThat(CodeTemporaire.base32(CLE)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
    }

    @Test
    void unCodeNeSertQuUneFois() {
        long pas = CodeTemporaire.pas(59);
        assertThat(CodeTemporaire.verifier(CLE, "287082", 59, 0)).hasValue(pas);
        assertThat(CodeTemporaire.verifier(CLE, "287082", 59, pas)).isEmpty();
        assertThat(CodeTemporaire.verifier(CLE, "287082", 59 + 30, 0)).hasValue(pas);
        assertThat(CodeTemporaire.verifier(CLE, "287082", 59 + 60, 0)).isEmpty();
        assertThat(CodeTemporaire.verifier(CLE, "000000", 59, 0)).isEmpty();
    }

    @Test
    void laCleSeRelitAvecLeMemeSecretSeulement() {
        String chiffre = CodeTemporaire.chiffrer(CLE, "secret");
        assertThat(chiffre).isNotEqualTo(CodeTemporaire.chiffrer(CLE, "secret"));
        assertThat(CodeTemporaire.dechiffrer(chiffre, "secret")).isEqualTo(CLE);
        assertThatThrownBy(() -> CodeTemporaire.dechiffrer(chiffre, "autre")).isInstanceOf(IllegalStateException.class);
    }
}
