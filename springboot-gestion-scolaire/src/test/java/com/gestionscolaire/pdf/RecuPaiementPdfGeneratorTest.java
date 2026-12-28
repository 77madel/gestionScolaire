package com.gestionscolaire.pdf;

import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.StatutPaiement;
import com.gestionscolaire.model.enums.TypePaiement;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Le reçu se télécharge quel que soit le montant, et indique ce qui reste à payer. */
class RecuPaiementPdfGeneratorTest {

    private static PaiementScolarite paiement(String montant) {
        Eleve eleve = new Eleve();
        eleve.setNom("Diallo");
        eleve.setPrenom("Awa");
        eleve.setMatricule("M-001");
        AnneeScolaire annee = new AnneeScolaire();
        annee.setLibelle("2026-2027");
        PaiementScolarite p = new PaiementScolarite();
        p.setEleve(eleve);
        p.setAnneeScolaire(annee);
        p.setType(TypePaiement.TRANCHE_SCOLARITE);
        p.setMontant(new BigDecimal(montant));
        p.setDatePaiement(LocalDate.now());
        p.setStatut(StatutPaiement.PARTIEL);
        p.setNumeroRecu("RECU-2026-0001");
        return p;
    }

    private static SituationPaiementDto situation(String payeScolarite, boolean grilleAbsente) {
        BigDecimal paye = new BigDecimal(payeScolarite);
        BigDecimal du = new BigDecimal("105000");
        BigDecimal payeTotal = paye.add(new BigDecimal("5000"));
        return new SituationPaiementDto(null, null, new BigDecimal("5000"), new BigDecimal("5000"),
                new BigDecimal("100000"), paye, du, payeTotal, du.subtract(payeTotal).max(BigDecimal.ZERO), 0,
                BigDecimal.ZERO, false, grilleAbsente, List.of());
    }

    private static String texte(byte[] pdf) throws Exception {
        try (PDDocument document = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    /** Avant : le séparateur de milliers français (U+202F) faisait échouer tout reçu à partir de 1 000 FCFA. */
    @Test
    void leRecuSeGenere_pourUnMontantAvecDesMilliers() throws Exception {
        String texte = texte(RecuPaiementPdfGenerator.generer(paiement("25000"), null));
        assertThat(texte).contains("25 000 FCFA").contains("RECU-2026-0001");
    }

    @Test
    void leRecuIndiqueLeResteAPayer() throws Exception {
        String texte = texte(RecuPaiementPdfGenerator.generer(paiement("25000"), null, situation("70000", false)));
        assertThat(texte).contains("Reste à payer").contains("30 000 FCFA").contains("payé 70 000 / 100 000 FCFA");
    }

    @Test
    void leRecuIndiqueSolde_quandToutEstPaye() throws Exception {
        String texte = texte(RecuPaiementPdfGenerator.generer(paiement("30000"), null, situation("100000", false)));
        assertThat(texte).contains("Soldé");
    }

    @Test
    void leRecuSignaleUnTarifAbsent_sansInventerDeReste() throws Exception {
        String texte = texte(RecuPaiementPdfGenerator.generer(paiement("30000"), null, situation("0", true)));
        assertThat(texte).contains("Aucun tarif").doesNotContain("Soldé");
    }

    @Test
    void unCaractereImprevuDansLeNomNeBloquePasLeRecu() throws Exception {
        PaiementScolarite p = paiement("1000");
        p.getEleve().setPrenom("Ŋaanaa");
        assertThat(texte(RecuPaiementPdfGenerator.generer(p, null))).contains("Diallo");
    }
}
