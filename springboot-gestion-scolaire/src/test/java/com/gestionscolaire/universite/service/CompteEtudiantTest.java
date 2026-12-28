package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.model.Tranche;
import com.gestionscolaire.universite.service.CompteEtudiant.Part;
import com.gestionscolaire.universite.web.FinanceDtos.EcheanceDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Échéancier : la somme est toujours égale au montant dû (EF-FIN-02). */
class CompteEtudiantTest {

    private static final LocalDate OCTOBRE = LocalDate.of(2026, 10, 15);
    private static final LocalDate JANVIER = LocalDate.of(2027, 1, 15);
    private static final LocalDate AVRIL = LocalDate.of(2027, 4, 15);

    @Test
    void lArrondiVaSurLaDernierePart() {
        List<Tranche> tiers = List.of(tranche(OCTOBRE, 33), tranche(JANVIER, 33), tranche(AVRIL, 34));
        for (long du : new long[]{1, 2, 99, 100_001, 150_000}) {
            assertThat(CompteEtudiant.partager(tiers, du, AVRIL).stream().mapToLong(Part::montant).sum()).isEqualTo(du);
        }
        assertThat(CompteEtudiant.partager(tiers, 0, AVRIL)).isEmpty();
        assertThat(CompteEtudiant.partager(List.of(), 5000, AVRIL)).containsExactly(new Part(AVRIL, 5000));
    }

    @Test
    void uneAideReduitLesDernieresEcheances() {
        List<Part> parts = List.of(new Part(OCTOBRE, 50), new Part(JANVIER, 50), new Part(AVRIL, 50));
        assertThat(CompteEtudiant.ajuster(parts, 120)).extracting(Part::montant).containsExactly(50L, 50L, 20L);
        assertThat(CompteEtudiant.ajuster(parts, 70)).extracting(Part::montant).containsExactly(50L, 20L);
        assertThat(CompteEtudiant.ajuster(parts, 200)).extracting(Part::montant).containsExactly(50L, 50L, 100L);
        assertThat(CompteEtudiant.ajuster(parts, 0)).isEmpty();
    }

    @Test
    void lePaiementRegleLaPlusAncienneEcheance() {
        List<Part> parts = List.of(new Part(OCTOBRE, 50), new Part(JANVIER, 50), new Part(AVRIL, 50));
        List<EcheanceDto> echeances = CompteEtudiant.regler(parts, 70, JANVIER.plusDays(1));
        assertThat(echeances).extracting(EcheanceDto::regle).containsExactly(50L, 20L, 0L);
        assertThat(echeances).extracting(EcheanceDto::enRetard).containsExactly(false, true, false);
        // Le jour même de l'échéance, rien n'est encore en retard.
        assertThat(CompteEtudiant.regler(parts, 50, JANVIER)).extracting(EcheanceDto::enRetard).containsOnly(false);
    }

    @Test
    void leModeleDeRelanceRefuseUnMotInconnu() {
        List<String> mots = TypeMessage.RELANCE.getMots();
        MotsMessage.verifier("Bonjour {prenom}, {retard} FCFA", mots);
        assertThatThrownBy(() -> MotsMessage.verifier("Bonjour {prénom}", mots)).isInstanceOf(RegleGestionException.class).hasMessageContaining("{prenom}");
        assertThat(MotsMessage.remplir("{nom} doit {retard}", Map.of("nom", "$1 Ba", "retard", "10 000"))).isEqualTo("$1 Ba doit 10 000");
    }

    private static Tranche tranche(LocalDate date, int part) {
        return Tranche.builder().echeance(date).part(part).build();
    }
}
