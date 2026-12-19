package com.gestionscolaire.pdf;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.CarteEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.enums.Cycle;
import com.gestionscolaire.regles.ModeleCarte;
import com.gestionscolaire.regles.ReglesCycleResolver;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Étape 6 : la carte dépend du cycle (carte scolaire, de lycéen, d'étudiant). */
@Tag("etape-6")
class CarteParCycleTest {

    private final ReglesCycleResolver resolver = ReglesCycleResolver.parDefaut();

    @Test
    void leModeleDeCarteSuitLeCycleDuNiveau() {
        assertThat(resolver.pour(Niveau.builder().cycle(Cycle.FONDAMENTAL_2).build()).modeleCarte()).isEqualTo(ModeleCarte.SCOLAIRE_FONDAMENTAL);
        assertThat(resolver.pour(Niveau.builder().cycle(Cycle.SECONDAIRE).build()).modeleCarte()).isEqualTo(ModeleCarte.LYCEEN);
        assertThat(resolver.pour(Niveau.builder().cycle(Cycle.UNIVERSITE).build()).modeleCarte()).isEqualTo(ModeleCarte.ETUDIANT);
    }

    @Test
    void laCarteDUnLyceenPorteLaMentionLyceen() throws Exception {
        assertThat(texte(ModeleCarte.LYCEEN)).contains("LYCÉEN — 10e A").doesNotContain("ÉTUDIANT");
        assertThat(texte(ModeleCarte.SCOLAIRE_FONDAMENTAL)).contains("ÉLÈVE — 10e A");
    }

    private static String texte(ModeleCarte modele) throws Exception {
        Eleve eleve = Eleve.builder().nom("Keita").prenom("Oumou").matricule("B-2026-00001").build();
        CarteEleve carte = CarteEleve.builder().eleve(eleve).qrCodeValeur("B-2026-00001")
                .anneeScolaire(AnneeScolaire.builder().libelle("2025-2026").build())
                .dateEdition(LocalDate.of(2025, 10, 1)).dateValidite(LocalDate.of(2026, 7, 31)).build();
        byte[] pdf = CartePdfGenerator.generer(carte, null, "10e A", "10e année", null, null, modele);
        try (PDDocument document = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }
}
