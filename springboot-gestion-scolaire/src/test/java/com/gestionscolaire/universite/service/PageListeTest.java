package com.gestionscolaire.universite.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class PageListeTest {

    @Test
    void uneGrandeListeSeLitParPagesDe50() {
        List<Integer> lignes = IntStream.range(0, 120).boxed().toList();
        assertThat(PageListe.page(lignes, 0)).hasSize(50).startsWith(0);
        assertThat(PageListe.page(lignes, 2)).hasSize(20).startsWith(100);
        assertThat(PageListe.page(lignes, 3)).isEmpty();
        assertThat(PageListe.page(lignes, Integer.MAX_VALUE)).isEmpty();
        assertThat(PageListe.page(lignes, -4)).startsWith(0);
    }

    @Test
    void laRechercheAccepteLeNomLePrenomEtLeMatricule() {
        assertThat(List.of("", "traoré awa", "Awa Traoré", "u-0042")).allMatch(r -> PageListe.correspond(r, "Traoré", "Awa", "U-0042"));
        assertThat(PageListe.correspond("Sow", "Traoré", "Awa", "U-0042")).isFalse();
    }
}
